package com.acadlytic.modules.colleges.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.colleges.dto.CorrectionRequestInput;
import com.acadlytic.modules.colleges.dto.CorrectionRequestResponse;
import com.acadlytic.modules.colleges.entity.*;
import com.acadlytic.modules.colleges.repository.CollegeCorrectionExplanationRepository;
import com.acadlytic.modules.colleges.repository.CollegeCorrectionRequestRepository;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationDocumentRepository;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class StructuredCorrectionService {

    public static final Set<String> ALLOWLISTED_INFO_TARGETS = ApplicationReadinessService.ALLOWLISTED_INFO_TARGETS;
    private static final int MAX_ACTIVE_DOCUMENTS = 5;

    private final CollegeCorrectionRequestRepository correctionRepository;
    private final CollegeCorrectionExplanationRepository explanationRepository;
    private final CollegeRegistrationDocumentRepository documentRepository;
    private final CollegeRegistrationRepository registrationRepository;
    private final ApplicationReadinessService readinessService;

    public StructuredCorrectionService(
            CollegeCorrectionRequestRepository correctionRepository,
            CollegeCorrectionExplanationRepository explanationRepository,
            CollegeRegistrationDocumentRepository documentRepository,
            CollegeRegistrationRepository registrationRepository,
            ApplicationReadinessService readinessService) {
        this.correctionRepository = correctionRepository;
        this.explanationRepository = explanationRepository;
        this.documentRepository = documentRepository;
        this.registrationRepository = registrationRepository;
        this.readinessService = readinessService;
    }

    @Transactional
    public List<CollegeCorrectionRequest> createForActionRequired(
            College college,
            CollegeRegistration reviewedRegistration,
            Long reviewerUserId,
            List<CorrectionRequestInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            throw new AppException(
                    "CORRECTION_ITEMS_REQUIRED",
                    "At least one structured correction item is required for ACTION_REQUIRED.",
                    HttpStatus.BAD_REQUEST);
        }

        List<CollegeRegistrationDocument> revisionDocs = documentRepository.findByRegistrationId(reviewedRegistration.getId());
        Set<Long> supersededIds = revisionDocs.stream()
                .map(CollegeRegistrationDocument::getReplacesDocumentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<CollegeRegistrationDocument> activeReviewedDocs = revisionDocs.stream()
                .filter(d -> !supersededIds.contains(d.getId()))
                .filter(d -> d.getFilePurgedAt() == null)
                .toList();

        // Repeated-cycle transition (IG-R1-05): handle OPEN, PENDING_REVIEW, and CARRIED_FORWARD
        List<CollegeCorrectionRequest> existingActive = correctionRepository
                .findByCollegeIdAndResolutionStatusInOrderByIdAsc(
                        college.getId(),
                        List.of(CorrectionResolutionStatus.OPEN, CorrectionResolutionStatus.PENDING_REVIEW, CorrectionResolutionStatus.CARRIED_FORWARD));

        Set<DocumentCategory> acceptedActiveCategories = activeReviewedDocs.stream()
                .filter(d -> d.getVerificationStatus() == DocumentVerificationStatus.ACCEPTED)
                .map(CollegeRegistrationDocument::getDocumentCategory)
                .collect(Collectors.toSet());

        Set<DocumentCategory> carriedForwardAdditionalCategories = EnumSet.noneOf(DocumentCategory.class);
        for (CollegeCorrectionRequest existing : existingActive) {
            if (existing.getTargetType() == CorrectionTargetType.ADDITIONAL_DOCUMENT
                    && existing.getTargetDocumentCategory() != null) {
                if (acceptedActiveCategories.contains(existing.getTargetDocumentCategory())) {
                    existing.setResolutionStatus(CorrectionResolutionStatus.ACCEPTED);
                    existing.setResolvedInRevisionId(reviewedRegistration.getId());
                } else {
                    existing.setResolutionStatus(CorrectionResolutionStatus.CARRIED_FORWARD);
                    carriedForwardAdditionalCategories.add(existing.getTargetDocumentCategory());
                }
                correctionRepository.save(existing);
            } else {
                existing.setResolutionStatus(CorrectionResolutionStatus.REJECTED);
                correctionRepository.save(existing);
            }
        }

        Set<String> seenKeys = new HashSet<>();
        for (DocumentCategory carriedCat : carriedForwardAdditionalCategories) {
            seenKeys.add("ADD_DOC:" + carriedCat.name());
        }

        // Union capacity baseline: mandatory (2) + active non-rejected optional docs + carried-forward additional requests (CR-02)
        Set<DocumentCategory> unionCategories = new HashSet<>(ApplicationReadinessService.MANDATORY_CATEGORIES);
        for (CollegeRegistrationDocument doc : activeReviewedDocs) {
            if (doc.getDocumentCategory() != null
                    && !doc.getDocumentCategory().isRequired()
                    && doc.getVerificationStatus() != DocumentVerificationStatus.REJECTED) {
                unionCategories.add(doc.getDocumentCategory());
            }
        }
        unionCategories.addAll(carriedForwardAdditionalCategories);

        List<CollegeCorrectionRequest> created = new ArrayList<>();
        for (CorrectionRequestInput input : inputs) {
            CollegeRegistrationDocument validatedDoc = validateInput(
                    college.getId(), reviewedRegistration.getId(), supersededIds, unionCategories, input, seenKeys);

            CollegeCorrectionRequest entity = new CollegeCorrectionRequest();
            entity.setCollegeId(college.getId());
            entity.setSourceRegistrationId(reviewedRegistration.getId());
            entity.setTargetType(input.targetType());
            if (input.targetType() == CorrectionTargetType.DOCUMENT_ISSUE && validatedDoc != null) {
                // Preserve source category metadata even if REJECTED doc is excluded from carry-forward (CR-01)
                entity.setTargetDocumentCategory(validatedDoc.getDocumentCategory());
                entity.setTargetDocumentId(validatedDoc.getId());
            } else {
                entity.setTargetDocumentCategory(input.targetDocumentCategory());
                entity.setTargetDocumentId(input.targetDocumentId());
            }
            entity.setTargetSectionOrField(input.targetSectionOrField() != null ? input.targetSectionOrField().trim() : null);
            entity.setReason(input.reason().trim());
            entity.setInstructions(input.instructions().trim());
            entity.setClarificationAllowed(Boolean.TRUE.equals(input.clarificationAllowed()));
            entity.setResolutionStatus(CorrectionResolutionStatus.OPEN);
            entity.setCreatedByUserId(reviewerUserId);
            created.add(correctionRepository.save(entity));
        }

        return created;
    }

    private CollegeRegistrationDocument validateInput(
            Long collegeId,
            Long registrationId,
            Set<Long> supersededIds,
            Set<DocumentCategory> unionCategories,
            CorrectionRequestInput input,
            Set<String> seenKeys) {
        if (input == null || input.targetType() == null) {
            throw new AppException("INVALID_CORRECTION_TARGET", "Correction target type is required.", HttpStatus.BAD_REQUEST);
        }
        if (input.reason() == null || input.reason().isBlank() || input.instructions() == null || input.instructions().isBlank()) {
            throw new AppException("CORRECTION_REASON_REQUIRED", "Correction reason and instructions are required.", HttpStatus.BAD_REQUEST);
        }
        if (input.reason().trim().length() > 500) {
            throw new AppException("VALIDATION_ERROR", "Correction reason must not exceed 500 characters.", HttpStatus.BAD_REQUEST);
        }
        if (input.instructions().trim().length() > 1000) {
            throw new AppException("VALIDATION_ERROR", "Correction instructions must not exceed 1000 characters.", HttpStatus.BAD_REQUEST);
        }

        switch (input.targetType()) {
            case DOCUMENT_ISSUE -> {
                if (input.targetDocumentId() == null || input.targetSectionOrField() != null) {
                    throw new AppException("INVALID_CORRECTION_TARGET", "DOCUMENT_ISSUE requires targetDocumentId only.", HttpStatus.BAD_REQUEST);
                }
                CollegeRegistrationDocument doc = documentRepository.findById(input.targetDocumentId())
                        .orElseThrow(() -> new AppException("INVALID_CORRECTION_TARGET", "Target document not found.", HttpStatus.BAD_REQUEST));
                if (!doc.getCollegeId().equals(collegeId)
                        || !doc.getRegistrationId().equals(registrationId)
                        || doc.getFilePurgedAt() != null
                        || supersededIds.contains(doc.getId())) {
                    throw new AppException("INVALID_CORRECTION_TARGET", "Target document is not an active document of the reviewed application revision.", HttpStatus.BAD_REQUEST);
                }
                if (input.targetDocumentCategory() != null && input.targetDocumentCategory() != doc.getDocumentCategory()) {
                    throw new AppException("INVALID_CORRECTION_TARGET", "Target document category does not match the referenced document.", HttpStatus.BAD_REQUEST);
                }
                String key = "DOC:" + doc.getId();
                if (!seenKeys.add(key)) {
                    throw new AppException("DUPLICATE_CORRECTION_TARGET", "Duplicate document correction target.", HttpStatus.BAD_REQUEST);
                }
                return doc;
            }
            case INFO_ISSUE -> {
                if (input.targetSectionOrField() == null || !ALLOWLISTED_INFO_TARGETS.contains(input.targetSectionOrField().trim())
                        || input.targetDocumentId() != null || input.targetDocumentCategory() != null) {
                    throw new AppException("INVALID_CORRECTION_TARGET", "Invalid or immutable information target.", HttpStatus.BAD_REQUEST);
                }
                String key = "INFO:" + input.targetSectionOrField().trim();
                if (!seenKeys.add(key)) {
                    throw new AppException("DUPLICATE_CORRECTION_TARGET", "Duplicate information correction target.", HttpStatus.BAD_REQUEST);
                }
                return null;
            }
            case ADDITIONAL_DOCUMENT -> {
                if (input.targetDocumentCategory() == null || input.targetDocumentCategory().isRequired()
                        || input.targetDocumentId() != null || input.targetSectionOrField() != null) {
                    throw new AppException("INVALID_CORRECTION_TARGET", "ADDITIONAL_DOCUMENT requires a conditional document category.", HttpStatus.BAD_REQUEST);
                }
                String key = "ADD_DOC:" + input.targetDocumentCategory().name();
                if (!seenKeys.add(key)) {
                    throw new AppException("DUPLICATE_CORRECTION_TARGET", "Duplicate or already carried-forward additional document request.", HttpStatus.BAD_REQUEST);
                }
                unionCategories.add(input.targetDocumentCategory());
                if (unionCategories.size() > MAX_ACTIVE_DOCUMENTS) {
                    throw new AppException("DOCUMENT_CAPACITY_EXCEEDED", "Additional document requests exceed the 5-document limit.", HttpStatus.BAD_REQUEST);
                }
                return null;
            }
        }
        return null;
    }

    @Transactional
    public void saveDraftExplanations(
            Long collegeId,
            CollegeRegistration draft,
            Long userId,
            Map<Long, String> explanations) {
        if (explanations == null || explanations.isEmpty()) {
            return;
        }
        List<CollegeCorrectionRequest> openItems = correctionRepository.findByCollegeIdAndResolutionStatusInOrderByIdAsc(
                collegeId, List.of(CorrectionResolutionStatus.OPEN, CorrectionResolutionStatus.CARRIED_FORWARD));
        Map<Long, CollegeCorrectionRequest> openById = openItems.stream()
                .collect(Collectors.toMap(CollegeCorrectionRequest::getId, item -> item));

        for (Map.Entry<Long, String> entry : explanations.entrySet()) {
            Long itemId = entry.getKey();
            CollegeCorrectionRequest item = openById.get(itemId);
            if (item == null) {
                throw new AppException("INVALID_EXPLANATION_TARGET", "Explanation ID does not belong to an open correction for this draft.", HttpStatus.BAD_REQUEST);
            }
            String rawValue = entry.getValue();
            if (rawValue == null || rawValue.isBlank()) {
                explanationRepository.findByCorrectionRequestIdAndRevisionId(itemId, draft.getId())
                        .ifPresent(explanationRepository::delete);
                continue;
            }
            if (!item.isClarificationAllowed()) {
                throw new AppException("INVALID_EXPLANATION_TARGET", "Clarification explanation is not permitted for correction ID " + itemId + ".", HttpStatus.BAD_REQUEST);
            }
            String trimmed = rawValue.trim();
            if (trimmed.length() > 1000) {
                throw new AppException("VALIDATION_ERROR", "Clarification explanation must not exceed 1000 characters.", HttpStatus.BAD_REQUEST);
            }

            CollegeCorrectionExplanation record = explanationRepository
                    .findByCorrectionRequestIdAndRevisionId(itemId, draft.getId())
                    .orElseGet(CollegeCorrectionExplanation::new);
            record.setCorrectionRequestId(itemId);
            record.setCollegeId(collegeId);
            record.setRevisionId(draft.getId());
            record.setExplanation(trimmed);
            record.setCreatedByUserId(userId);
            explanationRepository.save(record);

            item.setApplicantExplanation(trimmed);
            item.setAddressedInRevisionId(draft.getId());
            correctionRepository.save(item);
        }
    }

    @Transactional
    public void validateAndMarkResubmitted(
            Long collegeId,
            CollegeRegistration draft,
            Long userId,
            List<CollegeRegistrationDocument> allDraftDocs,
            Map<Long, String> explanations) {
        List<CollegeCorrectionRequest> openItems = correctionRepository.findByCollegeIdAndResolutionStatusInOrderByIdAsc(
                collegeId, List.of(CorrectionResolutionStatus.OPEN, CorrectionResolutionStatus.CARRIED_FORWARD));
        if (openItems.isEmpty()) {
            return;
        }

        if (explanations != null && !explanations.isEmpty()) {
            saveDraftExplanations(collegeId, draft, userId, explanations);
        }

        List<CollegeRegistrationDocument> activeDraftDocs = readinessService.filterActiveDocuments(allDraftDocs);
        Map<Long, CollegeRegistrationDocument> draftDocsById = allDraftDocs.stream()
                .collect(Collectors.toMap(CollegeRegistrationDocument::getId, d -> d, (a, b) -> a));

        Map<Long, String> draftRevisionExplanations = explanationRepository
                .findByCollegeIdAndRevisionIdOrderByIdAsc(collegeId, draft.getId()).stream()
                .collect(Collectors.toMap(
                        CollegeCorrectionExplanation::getCorrectionRequestId,
                        CollegeCorrectionExplanation::getExplanation,
                        (a, b) -> b));

        for (CollegeCorrectionRequest item : openItems) {
            switch (item.getTargetType()) {
                case ADDITIONAL_DOCUMENT -> {
                    boolean present = activeDraftDocs.stream().anyMatch(d ->
                            d.getDocumentCategory() == item.getTargetDocumentCategory()
                                    && d.getFilePurgedAt() == null
                                    && d.getVerificationStatus() != DocumentVerificationStatus.REJECTED);
                    if (!present) {
                        throw new AppException("REQUIRED_CONDITIONAL_DOCUMENT_MISSING",
                                "Requested conditional document " + item.getTargetDocumentCategory() + " must be uploaded before resubmission.",
                                HttpStatus.BAD_REQUEST);
                    }
                }
                case DOCUMENT_ISSUE -> {
                    if (!readinessService.isDocumentIssueSatisfied(item, activeDraftDocs, draftDocsById)) {
                        throw new AppException("DOCUMENT_CORRECTION_REQUIRED",
                                "Target document must be replaced with an active replacement in this draft before resubmission.",
                                HttpStatus.BAD_REQUEST);
                    }
                }
                case INFO_ISSUE -> {
                    CollegeRegistration source = registrationRepository.findById(item.getSourceRegistrationId()).orElse(null);
                    boolean changed = source != null && readinessService.hasTargetChanged(source, draft, item.getTargetSectionOrField());
                    String explanation = draftRevisionExplanations.get(item.getId());
                    if (!changed) {
                        if (!item.isClarificationAllowed() || explanation == null || explanation.isBlank()) {
                            throw new AppException("INFO_CORRECTION_REQUIRED",
                                    "Information target '" + item.getTargetSectionOrField() + "' must be updated before resubmission.",
                                    HttpStatus.BAD_REQUEST);
                        }
                    }
                    if (explanation != null && !explanation.isBlank()) {
                        item.setApplicantExplanation(explanation);
                    }
                }
            }
            item.setAddressedInRevisionId(draft.getId());
            item.setResolutionStatus(CorrectionResolutionStatus.PENDING_REVIEW);
            correctionRepository.save(item);
        }
    }

    @Transactional
    public void resolveOnFinalDecision(Long collegeId, Long currentRegistrationId, boolean approved) {
        List<CollegeCorrectionRequest> pending = correctionRepository.findByCollegeIdAndResolutionStatusInOrderByIdAsc(
                collegeId, List.of(CorrectionResolutionStatus.OPEN, CorrectionResolutionStatus.PENDING_REVIEW, CorrectionResolutionStatus.CARRIED_FORWARD));
        for (CollegeCorrectionRequest item : pending) {
            if (approved) {
                item.setResolutionStatus(CorrectionResolutionStatus.ACCEPTED);
                item.setResolvedInRevisionId(currentRegistrationId);
            } else {
                // IG-06: Rejection must not falsely mark corrections as accepted
                item.setResolutionStatus(CorrectionResolutionStatus.REJECTED);
            }
            correctionRepository.save(item);
        }
    }

    public Set<DocumentCategory> getRequiredConditionalCategories(Long collegeId) {
        List<CollegeCorrectionRequest> active = correctionRepository.findByCollegeIdAndResolutionStatusInOrderByIdAsc(
                collegeId, List.of(CorrectionResolutionStatus.OPEN, CorrectionResolutionStatus.PENDING_REVIEW, CorrectionResolutionStatus.CARRIED_FORWARD));
        Set<DocumentCategory> categories = new HashSet<>();
        for (CollegeCorrectionRequest item : active) {
            if (item.getTargetType() == CorrectionTargetType.ADDITIONAL_DOCUMENT && item.getTargetDocumentCategory() != null) {
                categories.add(item.getTargetDocumentCategory());
            }
        }
        return categories;
    }

    public List<CorrectionRequestResponse> getCorrectionResponsesForCollege(
            Long collegeId,
            CollegeRegistration activeRevision,
            List<CollegeRegistration> allRevisions,
            List<CollegeRegistrationDocument> activeRevisionDocs
    ) {
        List<CollegeCorrectionRequest> allItems = correctionRepository.findByCollegeIdOrderByIdAsc(collegeId);
        if (allItems.isEmpty()) {
            return List.of();
        }

        Map<Long, CollegeRegistration> registrationsById = allRevisions.stream()
                .collect(Collectors.toMap(CollegeRegistration::getId, r -> r, (a, b) -> a));

        Set<Long> targetDocIds = allItems.stream()
                .map(CollegeCorrectionRequest::getTargetDocumentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, CollegeRegistrationDocument> targetDocsById = targetDocIds.isEmpty()
                ? Map.of()
                : documentRepository.findAllById(targetDocIds).stream()
                        .collect(Collectors.toMap(CollegeRegistrationDocument::getId, d -> d, (a, b) -> a));

        Map<Long, String> activeDraftExplanations = activeRevision != null
                ? explanationRepository.findByCollegeIdAndRevisionIdOrderByIdAsc(collegeId, activeRevision.getId()).stream()
                        .collect(Collectors.toMap(
                                CollegeCorrectionExplanation::getCorrectionRequestId,
                                CollegeCorrectionExplanation::getExplanation,
                                (a, b) -> b))
                : Map.of();

        List<CollegeRegistrationDocument> activeDocs = readinessService.filterActiveDocuments(activeRevisionDocs);
        Map<Long, CollegeRegistrationDocument> allDocsById = activeRevisionDocs != null
                ? activeRevisionDocs.stream().collect(Collectors.toMap(CollegeRegistrationDocument::getId, d -> d, (a, b) -> a))
                : Map.of();

        return allItems.stream().map(item -> {
            String effectiveExplanation = activeDraftExplanations.getOrDefault(item.getId(), item.getApplicantExplanation());
            CollegeRegistrationDocument targetDoc = item.getTargetDocumentId() != null
                    ? targetDocsById.get(item.getTargetDocumentId())
                    : null;
            boolean addressed = readinessService.isCorrectionAddressedInDraft(
                    item, activeRevision, registrationsById, activeDocs, allDocsById, effectiveExplanation);
            return CorrectionRequestResponse.from(
                    item,
                    effectiveExplanation,
                    targetDoc != null ? targetDoc.getOriginalFilename() : null,
                    targetDoc != null ? targetDoc.getFileSizeBytes() : null,
                    addressed
            );
        }).toList();
    }

    public Map<Long, String> getDraftExplanationsMap(Long collegeId, Long revisionId) {
        if (revisionId == null) {
            return Map.of();
        }
        return explanationRepository.findByCollegeIdAndRevisionIdOrderByIdAsc(collegeId, revisionId).stream()
                .collect(Collectors.toMap(
                        CollegeCorrectionExplanation::getCorrectionRequestId,
                        CollegeCorrectionExplanation::getExplanation,
                        (a, b) -> b));
    }
}
