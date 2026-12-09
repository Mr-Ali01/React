package com.acadlytic;

import org.springframework.boot.SpringApplication;
import com.acadlytic.modules.academic.importer.AcademicDatasetImportCliRunner;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AcadlyticApplication {

    public static void main(String[] args) {
        if (AcademicDatasetImportCliRunner.isRequested(args)) {
            System.exit(AcademicDatasetImportCliRunner.run(args));
            return;
        }
        SpringApplication.run(AcadlyticApplication.class, args);
    }
}
