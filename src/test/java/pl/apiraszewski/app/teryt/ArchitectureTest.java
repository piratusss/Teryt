package pl.apiraszewski.app.teryt;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "pl.apiraszewski.app.teryt", importOptions = {ImportOption.DoNotIncludeTests.class})
public class ArchitectureTest {

  @ArchTest
  static final ArchRule domain_should_not_depend_on_endpoint =
      noClasses().that().resideInAPackage("..domain..")
          .should().dependOnClassesThat().resideInAPackage("..endpoint..");

  @ArchTest
  static final ArchRule controllers_should_be_named_controller =
      classes().that().resideInAPackage("..endpoint..")
          .and().areAnnotatedWith(RestController.class)
          .should().haveSimpleNameEndingWith("Controller");

  @ArchTest
  static final ArchRule services_should_reside_in_service_package =
      classes().that().haveSimpleNameEndingWith("Service")
          .should().resideInAPackage("..service..");

  @ArchTest
  static final ArchRule repositories_should_reside_in_repository_package =
      classes().that().haveSimpleNameEndingWith("Repository")
          .should().resideInAPackage("..repository..");

  @ArchTest
  static final ArchRule controllers_should_not_depend_on_repositories =
      noClasses().that().resideInAPackage("..endpoint..")
          .should().dependOnClassesThat().resideInAPackage("..repository..");
}
