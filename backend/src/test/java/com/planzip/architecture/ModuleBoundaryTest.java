package com.planzip.architecture;

import java.util.List;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

class ModuleBoundaryTest {

    private static final List<String> MODULES = List.of(
            "identity", "planning", "focus", "community", "media", "dashboard", "administration");
    private static final JavaClasses APPLICATION = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("com.planzip");

    @Test
    void outsideCallersUseOnlyThePublicApiOfEachModule() {
        for (String module : MODULES) {
            String moduleRoot = "com.planzip." + module;
            var moduleInternals = resideInAPackage(moduleRoot + "..")
                    .and(resideOutsideOfPackage(moduleRoot + ".api.."));
            noClasses().that().resideOutsideOfPackage(moduleRoot + "..")
                    .should().dependOnClassesThat(moduleInternals)
                    .check(APPLICATION);
        }
    }

    @Test
    void sharedTypesRemainIndependentOfBusinessModules() {
        String[] modulePackages = MODULES.stream().map(name -> "com.planzip." + name + "..")
                .toArray(String[]::new);
        noClasses().that().resideInAPackage("com.planzip.shared..")
                .should().dependOnClassesThat().resideInAnyPackage(modulePackages)
                .allowEmptyShould(true)
                .check(APPLICATION);
    }

    @Test
    void topLevelPackagesAreFreeOfCycles() {
        slices().matching("com.planzip.(*)..").should().beFreeOfCycles().check(APPLICATION);
    }
}
