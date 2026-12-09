package com.acadlytic.modules.academic.importer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.assertEquals;
class SignedDirectoryExecutionPolicyTest {
    @TempDir Path temp;
    @Test void signedAuthorityPlanBackupAndReplayChecks() throws Exception {
        assertEquals(26, SignedDirectoryPolicyChecks.verify(temp));
    }
}
