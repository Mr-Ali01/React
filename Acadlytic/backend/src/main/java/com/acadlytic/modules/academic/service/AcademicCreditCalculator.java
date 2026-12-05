package com.acadlytic.modules.academic.service;

import com.acadlytic.modules.academic.dto.CurriculumCreditSummary;
import com.acadlytic.modules.academic.dto.SemesterCreditSummary;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.ElectiveGroup;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
public class AcademicCreditCalculator {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    public SemesterCreditSummary calculateSemesterCredits(
            List<ElectiveGroup> groups,
            List<CurriculumSubject> subjects) {
        BigDecimal core = ZERO;
        BigDecimal availableElective = ZERO;
        for (CurriculumSubject subject : subjects) {
            BigDecimal c = subject.getCredits() == null ? ZERO : subject.getCredits();
            if (subject.getRequirementType() == CurriculumRequirementType.CORE) {
                core = core.add(c);
            } else if (subject.getRequirementType() == CurriculumRequirementType.ELECTIVE) {
                availableElective = availableElective.add(c);
            }
        }

        BigDecimal requiredElective = ZERO;
        for (ElectiveGroup group : groups) {
            if (group.getRequiredCredits() != null) {
                requiredElective = requiredElective.add(group.getRequiredCredits());
            }
        }

        BigDecimal totalRequired = core.add(requiredElective);
        return new SemesterCreditSummary(
                scale(core),
                scale(requiredElective),
                scale(availableElective),
                scale(totalRequired));
    }

    public CurriculumCreditSummary calculateCurriculumCredits(List<SemesterCreditSummary> semesterSummaries) {
        BigDecimal core = ZERO;
        BigDecimal requiredElective = ZERO;
        BigDecimal availableElective = ZERO;
        BigDecimal totalRequired = ZERO;
        for (SemesterCreditSummary s : semesterSummaries) {
            core = core.add(s.coreCredits());
            requiredElective = requiredElective.add(s.requiredElectiveCredits());
            availableElective = availableElective.add(s.availableElectiveCredits());
            totalRequired = totalRequired.add(s.totalRequiredCredits());
        }
        return new CurriculumCreditSummary(
                scale(core),
                scale(requiredElective),
                scale(availableElective),
                scale(totalRequired));
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }
}
