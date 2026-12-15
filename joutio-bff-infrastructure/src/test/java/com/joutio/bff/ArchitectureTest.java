package com.joutio.bff;

import com.joutio.axon.test.JoutioArchitectureRules;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Règles d'architecture communes (ADR 0004) : couches par packages, stéréotypes jMolecules. */
@AnalyzeClasses(packages = "com.joutio.bff", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule architecture = JoutioArchitectureRules.all();
}
