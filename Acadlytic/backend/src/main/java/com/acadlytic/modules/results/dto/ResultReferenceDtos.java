package com.acadlytic.modules.results.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ResultReferenceDtos {
    private ResultReferenceDtos() {}

    public enum AuthorityKind { AFFILIATED, AUTONOMOUS, INDEPENDENT }
    public enum ExamKind { REGULAR, SUPPLEMENTARY, BACKLOG, IMPROVEMENT }
    public enum CoverageKind { PARTIAL, FULL }

    public record Authority(@NotBlank @Size(max = 64) String code, @NotBlank @Size(max = 200) String name,
                            @NotNull AuthorityKind kind, @NotBlank @Size(max = 500) String evidence) {}

    public record Regulation(@NotNull @Positive Long authorityId, @NotBlank @Size(max = 64) String code,
                             @Positive int revision, @NotBlank @Size(max = 200) String name,
                             @NotBlank @Size(max = 500) String evidence) {}

    public record AuthorityScope(@NotNull @Positive Long regulationId, @NotNull @Positive Long courseId,
                                 @Positive Long curriculumId, @Positive Long batchId, @Positive Long academicYearId,
                                 @NotNull LocalDate validFrom, LocalDate validTo, @Positive Long supersedesId,
                                 @PositiveOrZero Long expectedVersion, @NotBlank @Size(max = 500) String evidence) {}

    public record ExternalIdentifier(@NotNull @Positive Long authorityId, @NotNull @Positive Long enrollmentId,
                                     @Positive Long examContextId,
                                     @NotBlank @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9_-]+") String namespace,
                                     @JsonDeserialize(using = IdentifierText.class) @NotBlank @Size(max = 128)
                                     String originalValue, boolean historicalAlias,
                                     @NotNull LocalDate validFrom, LocalDate validTo, @Positive Long supersedesId,
                                     @PositiveOrZero Long expectedVersion, @NotBlank @Size(max = 500) String evidence) {}

    public record SubjectEquivalence(@NotNull @Positive Long authorityScopeId,
                                     @NotNull @Positive Long sourceAssignmentId,
                                     @NotNull @Positive Long targetAssignmentId,
                                     @NotNull LocalDate validFrom, LocalDate validTo,
                                     @NotBlank @Size(max = 500) String evidence) {}

    public record ExamContext(@NotNull @Positive Long batchId, @NotNull @Positive Long semesterId,
                              @NotNull @Positive Long academicYearId, @NotBlank @Size(max = 64) String sessionCode,
                              @NotNull ExamKind kind, @NotNull LocalDate examDate,
                              @NotBlank @Size(max = 500) String evidence) {}

    public record PublicationRelease(@Positive Long previousReleaseId, @NotBlank @Size(max = 64) String releaseCode,
                                     @NotNull LocalDate publishedOn, @NotNull CoverageKind coverageKind,
                                     @NotBlank @Size(max = 1000) String declaredCoverage,
                                     @NotBlank @Size(max = 500) String evidence) {}

    public record ScopeRequest(@Positive Long courseId, @Positive Long curriculumId, @Positive Long batchId,
                               @Positive Long academicYearId, LocalDate asOf, @Positive Long examContextId,
                               @Positive Long enrollmentId, @Size(max = 64) String namespace,
                               @JsonDeserialize(using = IdentifierText.class) @Size(max = 128)
                               String identifier, @Positive Long sourceAssignmentId) {}

    public static final class IdentifierText extends JsonDeserializer<String> {
        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                return (String) context.handleUnexpectedToken(String.class, parser);
            }
            return parser.getText();
        }
    }

    public record ScopeResolution(String status, Long authorityScopeId, Long authorityId, Long regulationId,
                                  Long enrollmentId, Long semesterPlacementId,
                                  List<Map<String, Object>> allocations) {}

    public record Page(List<Map<String, Object>> items, int page, int size, long totalElements) {}
}
