package com.careeros.careeros_backend.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

class PublicManifestInspectorTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    @Test void petclinicStylePomReadsOnlyDirectRecognizedDeclarations() throws Exception {
        String pom="""
            <project xmlns="http://maven.apache.org/POM/4.0.0">
            <parent><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-parent</artifactId><version>PRIVATE_VALUE</version></parent>
            <dependencies>
              <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency>
              <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-data-jpa</artifactId></dependency>
              <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-thymeleaf</artifactId></dependency>
              <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-test</artifactId><scope>test</scope></dependency>
              <dependency><groupId>unknown</groupId><artifactId>PRIVATE_VALUE</artifactId></dependency>
            </dependencies>
            <properties><password>PRIVATE_VALUE</password></properties>
            <dependencyManagement><dependencies><dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-security</artifactId></dependency></dependencies></dependencyManagement>
            </project>
            """;
        List<String> signals=PublicManifestInspector.inspect("pom.xml",bytes(pom),mapper);
        assertTrue(signals.containsAll(List.of("Spring Boot parent — pom.xml","Spring Boot Web / MVC starter — pom.xml","Spring Data JPA starter — pom.xml","Thymeleaf template starter — pom.xml","Spring Boot test starter — pom.xml")));
        assertEquals(5,signals.size());assertFalse(signals.toString().contains("PRIVATE_VALUE"));
        assertFalse(signals.toString().contains("Spring Security"));
    }
    @Test void xmlRejectsDoctypeAndExternalEntityWithoutResolving(){
        String xml="<!DOCTYPE project [<!ENTITY x SYSTEM 'https://example.invalid/fixture'>]><project><parent><groupId>&x;</groupId></parent></project>";
        assertThrows(Exception.class,()->PublicManifestInspector.inspect("pom.xml",bytes(xml),mapper));
        assertThrows(Exception.class,()->PublicManifestInspector.inspect("pom.xml",bytes("<project>"),mapper));
    }
    @Test void packageAndRequirementsReturnOnlyKnownDependencyKeys(){
        assertDoesNotThrow(()->{
            var js=PublicManifestInspector.inspect("frontend/package.json",bytes("{\"dependencies\":{\"react\":\"PRIVATE_VALUE\",\"unknown\":\"PRIVATE_VALUE\"},\"scripts\":{\"vite\":\"PRIVATE_VALUE\"},\"devDependencies\":{\"vitest\":\"1\"}}"),mapper);
            assertTrue(js.containsAll(List.of("React — frontend/package.json","Vitest — frontend/package.json")));assertEquals(2,js.size());
            var py=PublicManifestInspector.inspect("requirements.txt",bytes("torch==2.0\nscikit_learn>=1.0\npytest\n-r private.txt\n--index-url https://example.invalid\nunknown==1\nflask @ https://example.invalid/a\n"),mapper);
            assertTrue(py.containsAll(List.of("PyTorch — requirements.txt","scikit-learn — requirements.txt","pytest — requirements.txt")));assertEquals(3,py.size());
            assertFalse(js.toString().contains("PRIVATE_VALUE"));assertFalse(py.toString().contains("example.invalid"));
        });
    }
    @Test void rejectsNonAllowlistedPathsUnsupportedParsersAndOversizedBlobs(){
        for(String path:List.of("other/pom.xml","../pom.xml","frontend/src/package.json","build.gradle","other/pyproject.toml","README.md",".env","backend/POM.XML"))
            assertThrows(Exception.class,()->PublicManifestInspector.inspect(path,bytes("{}"),mapper));
        assertThrows(Exception.class,()->PublicManifestInspector.inspect("package.json",new byte[PublicManifestInspector.MAX_BYTES+1],mapper));
    }
    @Test void pep621ReadsOnlyDependencyArraysAndDoesNotMistakeDescriptionsForDeclarations() throws Exception {
        String manifest="""
            [project]
            name = 'synthetic-package'
            description = '''
            [tool.poetry.dependencies]
            flask = "^1.0"
            '''
            # dependencies = ["django"]
            dependencies = [
              "fastapi[standard]>=0.1,<1.0", # inline comment
              'SQLModel>=1',
              "SQLAlchemy>=2",
              "pydantic",
              "alembic",
              "unknown-package>=1",
            ]
            [project.optional-dependencies]
            test = ["pytest (>=1,<2)", "httpx>=1"]
            [tool.ruff]
            dependencies = ["torch"]
            """;
        var result=PublicManifestInspector.inspectDetailed("backend/pyproject.toml",bytes(manifest),mapper);
        assertTrue(result.complete());
        assertEquals(7,result.signals().size());
        for(String name:List.of("FastAPI","SQLModel","SQLAlchemy","Pydantic","Alembic","pytest","HTTPX"))
            assertTrue(result.signals().contains(name+" — backend/pyproject.toml"));
        assertFalse(result.signals().toString().contains("Flask"));
        assertFalse(result.signals().toString().contains("unknown-package"));
    }
    @Test void poetryAndPep735RecognizeExactLiteralVersionDependencies() throws Exception {
        String manifest="""
            [tool.poetry]
            name = "synthetic-package"
            [tool.poetry.dependencies]
            python = "^3.12"
            fastapi = { extras = ["standard"], version = "^1.0" }
            "sqlalchemy" = '>=1,<3'
            sqlmodel = "^0.1"
            alembic = "1.2"
            opentelemetry-api = "^1.0"
            opentelemetry_sdk = "^1.0"
            [tool.poetry.group.test.dependencies]
            httpx = "^1.0"
            [dependency-groups]
            test = [
              "pytest (>=1.2,<2.0)",
              "pytest-cov>=1.0",
            ]
            """;
        var result=PublicManifestInspector.inspectDetailed("pyproject.toml",bytes(manifest),mapper);
        assertTrue(result.complete());
        assertEquals(9,result.signals().size());
        for(String name:List.of("FastAPI","SQLAlchemy","SQLModel","Alembic","OpenTelemetry API","OpenTelemetry SDK","HTTPX","pytest","pytest-cov"))
            assertTrue(result.signals().contains(name+" — pyproject.toml"));
    }
    @Test void dynamicAndUnsupportedDeclarationsArePartialWithoutEchoingRawContent() throws Exception {
        String manifest="""
            [project]
            dynamic = ["dependencies"]
            [project.optional-dependencies]
            test = ["pytest", "fastapi @ https://example.invalid/SECRET", "flask; python_version > '1'"]
            [tool.poetry.dependencies]
            sqlalchemy = { git = "https://example.invalid/SECRET" }
            sqlmodel = "^1.0"
            [dependency-groups]
            test = [{include-group = "SECRET"}, "httpx"]
            """;
        var result=PublicManifestInspector.inspectDetailed("pyproject.toml",bytes(manifest),mapper);
        assertFalse(result.complete());
        assertEquals(List.of("pytest — pyproject.toml","SQLModel — pyproject.toml","HTTPX — pyproject.toml"),result.signals());
        assertFalse(result.signals().toString().contains("SECRET"));
    }
    @Test void malformedOrUnboundedTomlFailsWithoutSourceText() {
        for(String bad:List.of("[project]\ndependencies = [\"fastapi\"",
            "[project]\ndependencies = [\"fastapi\"]\ndependencies = [\"flask\"]",
            "[project]\ndescription = '''SECRET",
            "[project]\ndependencies = [[[[[[[[[[[\"fastapi\"]]]]]]]]]]]")){
            Exception failure=assertThrows(Exception.class,
                ()->PublicManifestInspector.inspectDetailed("pyproject.toml",bytes(bad),mapper));
            assertFalse(String.valueOf(failure.getMessage()).contains("SECRET"));
        }
    }
}
