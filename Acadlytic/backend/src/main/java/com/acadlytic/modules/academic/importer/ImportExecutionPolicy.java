package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;

/** Trust boundary: default-deny, disposable test policy or independently signed directory policy. */
public interface ImportExecutionPolicy {
    default boolean isDisposableTarget(GenericAcademicDatasetImporter.VerifiedDbTarget target) { return false; }
    default boolean permitsSharedTarget(GenericAcademicDatasetImporter.VerifiedDbTarget target) { return false; }
    default boolean permitsPlan(DatasetBundle bundle, GenericAcademicDatasetImporter.VerifiedDbTarget target,
                                TrustedExecutionAuthorization authorization, java.util.List<OperationDetail> plan) {
        return isDisposableTarget(target);
    }
    boolean permits(DatasetBundle bundle, GenericAcademicDatasetImporter.VerifiedDbTarget target,
                    TrustedExecutionAuthorization authorization);
}
