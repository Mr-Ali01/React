package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import java.sql.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class V17TargetGuardUnitTest {

    @SuppressWarnings("unchecked")
    private GenericAcademicDatasetImporter importerWithMockDb(int maxFlywayVersion, boolean failOne, List<String> tablesPresent) throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        Connection conn = mock(Connection.class);
        DatabaseMetaData meta = mock(DatabaseMetaData.class);
        Statement stId = mock(Statement.class);
        ResultSet rsId = mock(ResultSet.class);
        Statement stHist = mock(Statement.class);
        ResultSet rsHist = mock(ResultSet.class);
        PreparedStatement psTables = mock(PreparedStatement.class);
        ResultSet rsTables = mock(ResultSet.class);

        when(meta.getDatabaseProductName()).thenReturn("MySQL");
        when(meta.getURL()).thenReturn("jdbc:mysql://127.0.0.1:3306/acadlytic?useSSL=false");
        when(conn.getMetaData()).thenReturn(meta);

        when(rsId.next()).thenReturn(true);
        when(rsId.getString(1)).thenReturn("acadlytic");
        when(rsId.getString(2)).thenReturn("localhost");
        when(rsId.getInt(3)).thenReturn(3306);
        when(rsId.getString(4)).thenReturn("8.4.0");
        when(rsId.getString(5)).thenReturn("11111111-1111-1111-1111-111111111111");
        when(stId.executeQuery(any())).thenReturn(rsId);

        int[] idx = {0};
        when(rsHist.next()).thenAnswer(inv -> ++idx[0] <= maxFlywayVersion);
        when(rsHist.getBoolean(2)).thenAnswer(inv -> !(failOne && idx[0] == maxFlywayVersion));
        when(rsHist.getString(1)).thenAnswer(inv -> Integer.toString(idx[0]));
        when(rsHist.getInt(3)).thenAnswer(inv -> 1000 + idx[0]);
        when(rsHist.wasNull()).thenReturn(false);
        when(stHist.executeQuery(any())).thenReturn(rsHist);

        when(conn.createStatement()).thenReturn(stId, stHist);

        int[] tIdx = {0};
        when(rsTables.next()).thenAnswer(inv -> ++tIdx[0] <= tablesPresent.size());
        when(rsTables.getString(1)).thenAnswer(inv -> tablesPresent.get(tIdx[0] - 1));
        when(psTables.executeQuery()).thenReturn(rsTables);
        when(conn.prepareStatement(any())).thenReturn(psTables);

        when(jdbc.execute(any(ConnectionCallback.class))).thenAnswer(inv -> {
            ConnectionCallback<?> cb = inv.getArgument(0);
            return cb.doInConnection(conn);
        });

        return new GenericAcademicDatasetImporter(
                mock(UniversityRepository.class),
                mock(CentralCourseRepository.class),
                mock(UniversityCentralCourseRepository.class),
                mock(CentralSubjectRepository.class),
                mock(CentralCurriculumRepository.class),
                mock(CentralSemesterRepository.class),
                mock(CentralElectiveGroupRepository.class),
                mock(CentralCurriculumSubjectRepository.class),
                jdbc,
                mock(PlatformTransactionManager.class),
                mock(ObjectProvider.class));
    }

    private static final List<String> V17_TABLES = List.of(
            "universities", "central_courses", "university_central_courses",
            "central_subjects", "central_curricula", "central_semesters",
            "central_elective_groups", "central_curriculum_subjects",
            "central_subject_requests", "academic_years");

    @Test
    void acceptsV15V16V17AndRejectsUnsupportedOrMissingSchema() throws Exception {
        assertEquals("acadlytic", importerWithMockDb(17, false, V17_TABLES).verifyActualDatabaseTarget("acadlytic").schema());
        assertEquals("acadlytic", importerWithMockDb(16, false, V17_TABLES).verifyActualDatabaseTarget("acadlytic").schema());
        assertEquals("acadlytic", importerWithMockDb(15, false, V17_TABLES).verifyActualDatabaseTarget("acadlytic").schema());

        assertThrows(IllegalStateException.class, () -> importerWithMockDb(14, false, V17_TABLES).verifyActualDatabaseTarget("acadlytic"));
        assertThrows(IllegalStateException.class, () -> importerWithMockDb(18, false, V17_TABLES).verifyActualDatabaseTarget("acadlytic"));
        assertThrows(IllegalStateException.class, () -> importerWithMockDb(17, true, V17_TABLES).verifyActualDatabaseTarget("acadlytic"));
        assertThrows(IllegalStateException.class, () -> importerWithMockDb(17, false, List.of("universities")).verifyActualDatabaseTarget("acadlytic"));
    }
}
