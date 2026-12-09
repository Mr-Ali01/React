package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.acadlytic.modules.academic.importer.SyntheticDatasetFixtures.*;

public class ImporterSmoke {
    private static int passed;
    private static void check(String label, boolean condition) {
        if (!condition) throw new AssertionError(label);
        System.out.println("PASS " + (++passed) + " " + label);
    }
    @FunctionalInterface interface Checked { void run() throws Exception; }
    private static void rejects(String label, Checked c) throws Exception {
        boolean rejected = false;
        try { c.run(); } catch (Exception expected) { rejected = true; }
        check(label, rejected);
    }
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("acadlytic-smoke-");
        var r = new DatasetContractReader(); var v = new DatasetContractValidator(); var b = full("SYN");
        Path good = write(dir.resolve("valid"), b); var parsed = r.readAndVerify(good);
        check("valid full canonical fixture", v.validate(parsed,false,Set.of(),Set.of()).isEmpty());
        check("exact fingerprint and 7-entity graph", parsed.datasetFingerprint().matches("[0-9a-f]{64}") && parsed.curricula().get(0).semesters().size()==2 && parsed.subjects().size()==3);
        rejects("immutable assignment list", () -> parsed.curricula().get(0).semesters().get(0).assignments().clear());
        Files.writeString(good.resolve("university.json"),"{}"); rejects("checksum mismatch", () -> r.readAndVerify(good));
        Path missing = write(dir.resolve("missing"), b); Files.delete(missing.resolve("subjects.json")); rejects("missing payload", () -> r.readAndVerify(missing));
        Path extra = write(dir.resolve("extra"), b); Files.writeString(extra.resolve("extra.json"),"{}"); rejects("unlisted payload", () -> r.readAndVerify(extra));
        replacePayloadAndRehash(extra,"extra.json","{}".getBytes(StandardCharsets.UTF_8)); rejects("listed unknown payload", () -> r.readAndVerify(extra));
        Path strict = write(dir.resolve("strict"), b); String original=Files.readString(strict.resolve("university.json"));
        replacePayloadAndRehash(strict,"university.json",("{\"schemaVersion\":\"1.0.0\","+original.substring(1)).getBytes(StandardCharsets.UTF_8)); rejects("duplicate JSON key", () -> r.readAndVerify(strict));
        replacePayloadAndRehash(strict,"university.json",(original+" {}").getBytes(StandardCharsets.UTF_8)); rejects("trailing JSON token", () -> r.readAndVerify(strict));
        replacePayloadAndRehash(strict,"university.json",("{\"unknown\":1,"+original.substring(1)).getBytes(StandardCharsets.UTF_8)); rejects("unknown property", () -> r.readAndVerify(strict));
        replacePayloadAndRehash(strict,"university.json",new byte[]{(byte)0xC3,(byte)0x28}); rejects("malformed UTF-8", () -> r.readAndVerify(strict));
        replacePayloadAndRehash(strict,"university.json",original.replace("\"code\":\"SYN\"","\"code\":\"OTHER\"").getBytes(StandardCharsets.UTF_8)); rejects("cross-file University mismatch", () -> r.readAndVerify(strict));
        rejects("parent traversal", () -> DatasetContractReader.resolveSafe(strict.toRealPath(),"../outside.json"));
        Path link = write(dir.resolve("link"), b); Path outside=dir.resolve("outside"); Files.move(link.resolve("curricula"),outside); Files.createSymbolicLink(link.resolve("curricula"),outside.toAbsolutePath()); rejects("intermediate symlink", () -> r.readAndVerify(link));
        check("research-only rejection", !v.validate(withManifest(b,"RESEARCH_ONLY",true),false,Set.of(),Set.of()).isEmpty());
        check("unknown readiness rejection", !v.validate(withManifest(b,"UNKNOWN",true),false,Set.of(),Set.of()).isEmpty());
        check("synthetic execution on untrusted target rejected by validator", !v.validate(b,true,Set.of(),Set.of()).isEmpty());
        check("release shape enforcement", !v.validate(release(b,"UNIVERSITY_ONLY",b.courses(),b.subjects(),b.curricula()),false,Set.of(),Set.of()).isEmpty());
        DatasetBundle inc=release(b,"CURRICULUM_FULL",List.of(),List.of(),b.curricula());
        check("missing dependency rejection",!v.validate(inc,false,Set.of(),Set.of()).isEmpty());
        check("existing identity dependencies accepted structurally",v.validate(inc,false,Set.of("CS101"),Set.of("SUB1::CS","SUB2::CS","SUB3::CS")).isEmpty());
        check("credit DECIMAL(4,2) overflow rejection",v.validate(withCore(b,coreWith(b,"100.00","100.00",null)),false,Set.of(),Set.of()).stream().anyMatch(e->e.contains("Invalid credits")));
        check("mark DECIMAL(6,2) overflow rejection",v.validate(withCore(b,coreWith(b,"4.00","10000.00",null)),false,Set.of(),Set.of()).stream().anyMatch(e->e.contains("maxMarks")));
        check("passing marks without max rejected",v.validate(withCore(b,coreWith(b,"4.00",null,"40.00")),false,Set.of(),Set.of()).stream().anyMatch(e->e.contains("passingMarks")));
        check("nullable passing marks accepted",v.validate(withCore(b,coreWith(b,"4.00","100.00",null)),false,Set.of(),Set.of()).isEmpty());
        var sems=b.curricula().get(0).semesters(); var s=sems.get(1);
        var bad=new SemesterPayload(2,s.name(),List.of(new ElectiveGroupPayload("EG1","Elective",1,1,bd("4.00"))),s.assignments());
        check("actual elective feasibility rejection",v.validate(withSemesters(b,List.of(sems.get(0),bad)),false,Set.of(),Set.of()).stream().anyMatch(e->e.contains("Elective feasibility failed")));
        check("normal startup without CLI flags not routed",!AcademicDatasetImportCliRunner.isRequested(new String[0]));
        check("explicit importer disable retains normal route",!AcademicDatasetImportCliRunner.isRequested(new String[]{"--acadlytic.importer.enabled=false"}));
        System.out.println("SMOKE CHECKS PASSED="+passed+" (not JUnit or MySQL integration verification)");
    }
}
