package com.acadlytic.modules.academic.importer;
import java.nio.file.Path;
import java.util.Arrays;
/** Test-scope-only child entrypoint; actual production CLI uses fixed OS trust root. */
public final class SignedDirectoryCliTestMain {
    public static void main(String[] args) {
        System.exit(AcademicDatasetImportCliRunner.runWithTrustRoot(Arrays.copyOfRange(args,1,args.length), Path.of(args[0])));
    }
}
