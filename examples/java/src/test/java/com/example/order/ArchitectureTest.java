package com.example.order;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.example.order", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "com.example.order";
    private static final String DOMAIN = ROOT + ".domain..";
    private static final String APPLICATION = ROOT + ".application..";
    private static final String SERVICES = ROOT + ".application";
    private static final String USE_CASES = ROOT + ".application.usecase";
    private static final String PORTS = ROOT + ".application.port.outbound";
    private static final String ADAPTERS = ROOT + ".adapter..";
    private static final String INBOUND = ROOT + ".adapter.inbound..";
    private static final String OUTBOUND = ROOT + ".adapter.outbound..";
    private static final String SHARED_LLM = ROOT + ".adapter.llm..";

    @ArchTest
    static final ArchRule domainOnlyDependsOnTheJdk = classes()
            .that().resideInAPackage(DOMAIN)
            .should().onlyDependOnClassesThat().resideInAnyPackage(DOMAIN, "java..", "org.jspecify..")
            .because("ARCH-002: business rules use no framework and do no I/O");

    @ArchTest
    static final ArchRule applicationOnlyDependsOnTheDomain = classes()
            .that().resideInAPackage(APPLICATION)
            .should().onlyDependOnClassesThat().resideInAnyPackage(APPLICATION, DOMAIN, "java..", "org.jspecify..")
            .because("ARCH-002: the application knows the domain and its own ports, nothing technical");

    @ArchTest
    static final ArchRule inboundAdaptersOnlyCallUseCases = noClasses()
            .that().resideInAPackage(INBOUND)
            .should().dependOnClassesThat().resideInAnyPackage(OUTBOUND, PORTS)
            .because("HEXA-002: every entry point goes through a use case");

    @ArchTest
    static final ArchRule outboundAdaptersNeverDriveTheApplication = noClasses()
            .that().resideInAPackage(OUTBOUND)
            .should().dependOnClassesThat().resideInAnyPackage(INBOUND, USE_CASES)
            .because("HEXA-003: an outbound adapter only implements a port");

    @ArchTest
    static final ArchRule adaptersNeverUseServices = noClasses()
            .that().resideInAPackage(ADAPTERS)
            .should().dependOnClassesThat().resideInAPackage(SERVICES)
            .because("HEXA-002, HEXA-003: adapters know interfaces, never their implementation");

    @ArchTest
    static final ArchRule sharedLlmCodeBelongsToNoSide = noClasses()
            .that().resideInAPackage(SHARED_LLM)
            .should().dependOnClassesThat().resideInAnyPackage(INBOUND, OUTBOUND)
            .because("HEXA-003: code shared by the tools and the agent depends on neither");

    @ArchTest
    static final ArchRule useCasesAreInterfacesNamedUseCase = classes()
            .that().resideInAPackage(USE_CASES).and().areTopLevelClasses()
            .should().beInterfaces().andShould().haveSimpleNameEndingWith("UseCase")
            .because("HEXA-004: the name says the layer");

    @ArchTest
    static final ArchRule portsAreInterfacesNamedPort = classes()
            .that().resideInAPackage(PORTS).and().areTopLevelClasses()
            .should().beInterfaces().andShould().haveSimpleNameEndingWith("Port")
            .because("HEXA-004: the name says the layer");

    @ArchTest
    static final ArchRule servicesAreNamedService = classes()
            .that().resideInAPackage(SERVICES).and().areTopLevelClasses()
            .should().haveSimpleNameEndingWith("Service")
            .because("HEXA-004: use case implementations are named XxxService");
}
