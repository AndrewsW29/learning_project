package com.gym;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.gym", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

  @ArchTest
  static final ArchRule DOMAIN_HAS_NO_FRAMEWORK_DEPENDENCIES =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "io.quarkus..", "jakarta..", "com.fasterxml..", "org.hibernate..", "io.smallrye..")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule LAYERS_POINT_INWARD =
      layeredArchitecture()
          .consideringOnlyDependenciesInLayers()
          .layer("Domain")
          .definedBy("com.gym.(*).domain..")
          .layer("Application")
          .definedBy("com.gym.(*).application..")
          .layer("Infrastructure")
          .definedBy("com.gym.(*).infrastructure..")
          .layer("Api")
          .definedBy("com.gym.(*).api..")
          .whereLayer("Api")
          .mayNotBeAccessedByAnyLayer()
          .whereLayer("Infrastructure")
          .mayOnlyBeAccessedByLayers("Api")
          .whereLayer("Application")
          .mayOnlyBeAccessedByLayers("Infrastructure", "Api")
          .allowEmptyShould(true);
}
