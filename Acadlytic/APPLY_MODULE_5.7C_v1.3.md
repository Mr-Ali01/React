# Apply Module 5.7C direct remediation v1.3

1. Back up or commit the current backend changes before applying. This patch was generated from the uploaded v1.2 `backend.zip`; do not apply blindly to a newer divergent version.
2. Extract this ZIP **into `C:\React\Acadlytic\`**, not inside its `backend` directory. The archive paths already start with `backend/` and `docs/`. Replace only matching files when prompted. The manifest lists baseline and replacement SHA-256 hashes. No files need deletion.
3. Start Docker Desktop. Do not start or run the actual importer CLI. Run exactly:

```powershell
cd C:\React\Acadlytic
mvn -f backend/pom.xml clean test "-Dtest=GenericAcademicDatasetImporterTest,GenericAcademicDatasetImporterIT"
```

4. Return the final Maven summary. If there is any error, return the complete matching Surefire report(s) in `backend/target/surefire-reports/`. The new tests use a fresh disposable MySQL container, not the shared database.

**Evidence:** All 304 production sources compiled in the sandbox using Java 21 and the uploaded JAR dependencies; 27 standalone reader/validator checks passed; the actual process refused runtime EXECUTE with exit code 1. Maven/JUnit/Testcontainers verification is pending. No actual database import is authorized. Production writes remain deliberately disabled until independent approval and backup infrastructure is provisioned.
