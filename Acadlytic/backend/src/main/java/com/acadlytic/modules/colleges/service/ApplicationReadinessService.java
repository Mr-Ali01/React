package com.acadlytic.modules.colleges.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.colleges.entity.CollegeCorrectionRequest;
import com.acadlytic.modules.colleges.entity.CollegeRegistration;
import com.acadlytic.modules.colleges.entity.CollegeRegistrationDocument;
import com.acadlytic.modules.colleges.entity.CorrectionResolutionStatus;
import com.acadlytic.modules.colleges.entity.CorrectionTargetType;
import com.acadlytic.modules.colleges.entity.DocumentCategory;
import com.acadlytic.modules.colleges.entity.DocumentVerificationProvenance;
import com.acadlytic.modules.colleges.entity.DocumentVerificationStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Shared authoritative readiness, replacement lineage, and target-comparison calculator (CR-01, CR-05, IG-R1-01).
 */
@Service
public class ApplicationReadinessService {

    public static final Set<DocumentCategory> MANDATORY_CATEGORIES = EnumSet.of(
            DocumentCategory.UNIVERSITY_AFFILIATION_CERTIFICATE,
            DocumentCategory.AUTHORIZED_SIGNATORY_ID
    );

    public static final Set<String> ALLOWLISTED_INFO_TARGETS = Set.of(
            "legalName",
            "affiliatedUniversityName",
            "addressLine1",
            "addressLine2",
            "city",
            "state",
            "country",
            "postalCode",
            "contactPhone",
            "websiteUrl",
            "INSTITUTIONAL_PROFILE",
            "UNIVERSITY_AFFILIATION",
            "CONTACT_AND_ADDRESS"
    );

    public record OwnerReadinessSummary(
            Set<DocumentCategory> requiredCategories,
            int requiredDocumentCount,
            int satisfiedRequiredDocumentCount,
            boolean requiredDocumentsUploaded,
            int openCorrectionCount,
            int addressedCorrectionCount,
            boolean canSubmitForReview
    ) {}

    public record ReviewerReadinessSummary(
            int totalActiveDocuments,
            int acceptedCount,
            int pendingCount,
            int rejectedCount,
            int requiredDocumentCount,
            boolean documentReviewComplete,
            boolean readyForApproval
    ) {}

    public List<CollegeRegistrationDocument> filterActiveDocuments(List<CollegeRegistrationDocument> allDocs) {
        if (allDocs == null || allDocs.isEmpty()) {
            return List.of();
        }
        Set<Long> supersededIds = allDocs.stream()
                .map(CollegeRegistrationDocument::getReplacesDocumentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return allDocs.stream()
                .filter(d -> !supersededIds.contains(d.getId()))
                .filter(d -> d.getFilePurgedAt() == null)
                .toList();
    }

    /**
     * Multi-generation document replacement lineage validation (CR-01, IG-R1-01).
     * Rejects unchanged CARRIED_FORWARD docs, unrelated categories, and cycles.
     */
    public boolean isDocumentIssueSatisfied(
            CollegeCorrectionRequest item,
            List<CollegeRegistrationDocument> activeDraftDocs,
            Map<Long, CollegeRegistrationDocument> allDraftDocsById
    ) {
        Long targetDocId = item.getTargetDocumentId();
        DocumentCategory targetCategory = item.getTargetDocumentCategory();
        if (targetDocId == null || activeDraftDocs == null || activeDraftDocs.isEmpty()) {
            return false;
        }
        for (CollegeRegistrationDocument candidate : activeDraftDocs) {
            if (candidate.getFilePurgedAt() != null) {
                continue;
            }
            if (candidate.getVerificationStatus() == DocumentVerificationStatus.REJECTED) {
                continue;
            }
            if (candidate.getVerificationProvenance() == DocumentVerificationProvenance.CARRIED_FORWARD) {
                continue;
            }
            if (targetCategory != null && candidate.getDocumentCategory() != targetCategory) {
                continue;
            }
            if (isDescendantReplacementOf(candidate, targetDocId, allDraftDocsById)) {
                return true;
            }
        }
        return false;
    }

    private boolean isDescendantReplacementOf(
            CollegeRegistrationDocument candidate,
            Long targetDocId,
            Map<Long, CollegeRegistrationDocument> allDraftDocsById
    ) {
        Set<Long> visited = new HashSet<>();
        Long cursor = candidate.getReplacesDocumentId();
        while (cursor != null && visited.add(cursor)) {
            if (Objects.equals(cursor, targetDocId)) {
                return true;
            }
            CollegeRegistrationDocument prev = allDraftDocsById != null ? allDraftDocsById.get(cursor) : null;
            if (prev == null) {
                break;
            }
            if (Objects.equals(prev.getSourceDocumentId(), targetDocId)) {
                return true;
            }
            cursor = prev.getReplacesDocumentId();
        }
        return false;
    }

    /**
     * Exhaustive INFO_ISSUE target comparison without any default-true fallback (BD-R1-02).
     */
    public boolean hasTargetChanged(CollegeRegistration source, CollegeRegistration draft, String target) {
        if (target == null || !ALLOWLISTED_INFO_TARGETS.contains(target.trim())) {
            throw new AppException(
                    "INVALID_CORRECTION_TARGET",
                    "Unsupported or immutable information correction target: " + target,
                    HttpStatus.BAD_REQUEST);
        }
        String normalized = target.trim();
        return switch (normalized) {
            case "legalName", "INSTITUTIONAL_PROFILE" ->
                    !Objects.equals(trimOrNull(source.getLegalName()), trimOrNull(draft.getLegalName()));
            case "affiliatedUniversityName", "UNIVERSITY_AFFILIATION" ->
                    !Objects.equals(trimOrNull(source.getAffiliatedUniversityName()), trimOrNull(draft.getAffiliatedUniversityName()));
            case "addressLine1" ->
                    !Objects.equals(trimOrNull(source.getAddressLine1()), trimOrNull(draft.getAddressLine1()));
            case "addressLine2" ->
                    !Objects.equals(trimOrNull(source.getAddressLine2()), trimOrNull(draft.getAddressLine2()));
            case "city" ->
                    !Objects.equals(trimOrNull(source.getCity()), trimOrNull(draft.getCity()));
            case "state" ->
                    !Objects.equals(trimOrNull(source.getState()), trimOrNull(draft.getState()));
            case "country" ->
                    !Objects.equals(trimOrNull(source.getCountry()), trimOrNull(draft.getCountry()));
            case "postalCode" ->
                    !Objects.equals(trimOrNull(source.getPostalCode()), trimOrNull(draft.getPostalCode()));
            case "contactPhone" ->
                    !Objects.equals(trimOrNull(source.getContactPhone()), trimOrNull(draft.getContactPhone()));
            case "websiteUrl" ->
                    !Objects.equals(trimOrNull(source.getWebsiteUrl()), trimOrNull(draft.getWebsiteUrl()));
            case "CONTACT_AND_ADDRESS" ->
                    !Objects.equals(trimOrNull(source.getAddressLine1()), trimOrNull(draft.getAddressLine1()))
                            || !Objects.equals(trimOrNull(source.getAddressLine2()), trimOrNull(draft.getAddressLine2()))
                            || !Objects.equals(trimOrNull(source.getCity()), trimOrNull(draft.getCity()))
                            || !Objects.equals(trimOrNull(source.getState()), trimOrNull(draft.getState()))
                            || !Objects.equals(trimOrNull(source.getCountry()), trimOrNull(draft.getCountry()))
                            || !Objects.equals(trimOrNull(source.getPostalCode()), trimOrNull(draft.getPostalCode()))
                            || !Objects.equals(trimOrNull(source.getContactPhone()), trimOrNull(draft.getContactPhone()))
                            || !Objects.equals(trimOrNull(source.getWebsiteUrl()), trimOrNull(draft.getWebsiteUrl()));
            default -> throw new AppException(
                    "INVALID_CORRECTION_TARGET",
                    "Unsupported information correction target: " + normalized,
                    HttpStatus.BAD_REQUEST);
        };
    }

    public boolean isCorrectionAddressedInDraft(
            CollegeCorrectionRequest item,
            CollegeRegistration draft,
            Map<Long, CollegeRegistration> registrationsById,
            List<CollegeRegistrationDocument> activeDraftDocs,
            Map<Long, CollegeRegistrationDocument> allDraftDocsById,
            String effectiveExplanation
    ) {
        if (item.getResolutionStatus() == CorrectionResolutionStatus.ACCEPTED
                || item.getResolutionStatus() == CorrectionResolutionStatus.PENDING_REVIEW) {
            return true;
        }
        return switch (item.getTargetType()) {
            case ADDITIONAL_DOCUMENT -> activeDraftDocs.stream().anyMatch(d ->
                    d.getDocumentCategory() == item.getTargetDocumentCategory()
                            && d.getFilePurgedAt() == null
                            && d.getVerificationStatus() != DocumentVerificationStatus.REJECTED);
            case DOCUMENT_ISSUE -> isDocumentIssueSatisfied(item, activeDraftDocs, allDraftDocsById);
            case INFO_ISSUE -> {
                CollegeRegistration source = registrationsById.get(item.getSourceRegistrationId());
                if (source == null || draft == null) {
                    yield false;
                }
                boolean changed = hasTargetChanged(source, draft, item.getTargetSectionOrField());
                if (changed) {
                    yield true;
                }
                yield item.isClarificationAllowed() && effectiveExplanation != null && !effectiveExplanation.isBlank();
            }
        };
    }

    public OwnerReadinessSummary computeOwnerReadiness(
            boolean isDraft,
            boolean emailVerified,
            CollegeRegistration latestRevision,
            List<CollegeRegistrationDocument> allRevisionDocs,
            List<CollegeCorrectionRequest> allCorrections,
            Map<Long, CollegeRegistration> registrationsById,
            Map<Long, String> draftExplanations
    ) {
        List<CollegeRegistrationDocument> activeDocs = filterActiveDocuments(allRevisionDocs);
        Map<Long, CollegeRegistrationDocument> allDocsById = allRevisionDocs.stream()
                .collect(Collectors.toMap(CollegeRegistrationDocument::getId, d -> d, (a, b) -> a));

        List<CollegeCorrectionRequest> openItems = allCorrections.stream()
                .filter(c -> c.getResolutionStatus() == CorrectionResolutionStatus.OPEN
                        || c.getResolutionStatus() == CorrectionResolutionStatus.CARRIED_FORWARD)
                .toList();

        Set<DocumentCategory> requiredCategories = new HashSet<>(MANDATORY_CATEGORIES);
        for (CollegeCorrectionRequest item : openItems) {
            if (item.getTargetType() == CorrectionTargetType.ADDITIONAL_DOCUMENT
                    && item.getTargetDocumentCategory() != null) {
                requiredCategories.add(item.getTargetDocumentCategory());
            }
        }

        Set<DocumentCategory> satisfiedCategories = activeDocs.stream()
                .filter(d -> d.getVerificationStatus() != DocumentVerificationStatus.REJECTED)
                .map(CollegeRegistrationDocument::getDocumentCategory)
                .collect(Collectors.toSet());

        int satisfiedRequiredCount = (int) requiredCategories.stream()
                .filter(satisfiedCategories::contains)
                .count();
        boolean requiredDocsUploaded = satisfiedRequiredCount == requiredCategories.size();

        int addressedCount = 0;
        for (CollegeCorrectionRequest item : openItems) {
            String explanation = draftExplanations != null ? draftExplanations.get(item.getId()) : item.getApplicantExplanation();
            if (isCorrectionAddressedInDraft(item, latestRevision, registrationsById, activeDocs, allDocsById, explanation)) {
                addressedCount++;
            }
        }

        boolean allCorrectionsAddressed = addressedCount == openItems.size();
        boolean canSubmit = isDraft && emailVerified && requiredDocsUploaded && allCorrectionsAddressed;

        return new OwnerReadinessSummary(
                requiredCategories,
                requiredCategories.size(),
                satisfiedRequiredCount,
                requiredDocsUploaded,
                openItems.size(),
                addressedCount,
                canSubmit
        );
    }

    public ReviewerReadinessSummary computeReviewerReadiness(
            List<CollegeRegistrationDocument> activeDocs,
            Set<DocumentCategory> requiredConditionalCategories
    ) {
        List<CollegeRegistrationDocument> safeDocs = activeDocs != null ? activeDocs : List.of();
        int accepted = 0;
        int pending = 0;
        int rejected = 0;
        Set<DocumentCategory> activeCategories = EnumSet.noneOf(DocumentCategory.class);
        for (CollegeRegistrationDocument doc : safeDocs) {
            if (doc.getDocumentCategory() != null) {
                activeCategories.add(doc.getDocumentCategory());
            }
            DocumentVerificationStatus status = doc.getVerificationStatus();
            if (status == DocumentVerificationStatus.ACCEPTED) {
                accepted++;
            } else if (status == DocumentVerificationStatus.REJECTED) {
                rejected++;
            } else {
                pending++;
            }
        }

        Set<DocumentCategory> requiredCategories = new HashSet<>(MANDATORY_CATEGORIES);
        if (requiredConditionalCategories != null) {
            requiredCategories.addAll(requiredConditionalCategories);
        }

        boolean allRequiredPresent = activeCategories.containsAll(requiredCategories);
        boolean docReviewComplete = !safeDocs.isEmpty() && pending == 0;
        boolean readyForApproval = allRequiredPresent && rejected == 0 && pending == 0;

        return new ReviewerReadinessSummary(
                safeDocs.size(),
                accepted,
                pending,
                rejected,
                requiredCategories.size(),
                docReviewComplete,
                readyForApproval
        );
    }

    private String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }
}
