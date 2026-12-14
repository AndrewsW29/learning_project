package com.gym;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** docs/swagger/openapi.yaml is the source of truth (constitution VI); the code must match it. */
class ContractTest {

  private static final File CONTRACT = new File("../../docs/swagger/openapi.yaml");
  private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "patch", "delete");
  private static final Set<String> STANDARD_ERRORS = Set.of("400", "401", "429", "500");

  private static JsonNode contract;

  @BeforeAll
  static void load() throws IOException {
    contract = new YAMLMapper().readTree(CONTRACT);
  }

  /** Routes that exist in the code but not in the contract. */
  static Set<String> undocumented(Set<String> implemented, Set<String> documented) {
    Set<String> missing = new TreeSet<>(implemented);
    missing.removeAll(documented);
    return missing;
  }

  @Test
  void aRouteMissingFromTheContractIsReported() {
    assertThat(undocumented(Set.of("GET /a", "POST /b"), Set.of("GET /a")))
        .containsExactly("POST /b");
    assertThat(undocumented(Set.of("GET /a"), Set.of("GET /a"))).isEmpty();
  }

  @Test
  void everyImplementedRouteIsInTheContract() {
    assertThat(undocumented(implementedRoutes(), documentedRoutes())).isEmpty();
  }

  @Test
  void everyOperationDocumentsTheStandardErrorResponses() {
    JsonNode paths = contract.get("paths");
    Set<String> problems = new TreeSet<>();
    for (Iterator<Map.Entry<String, JsonNode>> p = paths.fields(); p.hasNext(); ) {
      var path = p.next();
      for (Iterator<Map.Entry<String, JsonNode>> o = path.getValue().fields(); o.hasNext(); ) {
        var operation = o.next();
        if (!HTTP_METHODS.contains(operation.getKey())) {
          continue;
        }
        JsonNode responses = operation.getValue().get("responses");
        for (String code : STANDARD_ERRORS) {
          if (!responses.has(code)) {
            problems.add(operation.getKey().toUpperCase() + " " + path.getKey() + " lacks " + code);
          }
        }
      }
    }
    assertThat(problems).isEmpty();
  }

  @Test
  void errorResponsesUseTheProblemFormat() {
    JsonNode responses = contract.get("components").get("responses");
    for (String name :
        Set.of("BadRequest", "Unauthorized", "TooManyRequests", "InternalServerError")) {
      assertThat(responses.get(name).get("content").has("application/problem+json"))
          .as(name)
          .isTrue();
    }
  }

  private static Set<String> documentedRoutes() {
    Set<String> routes = new TreeSet<>();
    for (Iterator<Map.Entry<String, JsonNode>> p = contract.get("paths").fields(); p.hasNext(); ) {
      var path = p.next();
      for (Iterator<String> m = path.getValue().fieldNames(); m.hasNext(); ) {
        String method = m.next();
        if (HTTP_METHODS.contains(method)) {
          routes.add(method.toUpperCase() + " " + path.getKey());
        }
      }
    }
    return routes;
  }

  private static Set<String> implementedRoutes() {
    Set<String> routes = new TreeSet<>();
    var classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.gym");
    for (JavaClass type : classes) {
      if (!type.isAnnotatedWith(Path.class)) {
        continue;
      }
      String base = type.getAnnotationOfType(Path.class).value();
      for (JavaMethod method : type.getMethods()) {
        String verb = verb(method);
        if (verb == null) {
          continue;
        }
        String sub =
            method.isAnnotatedWith(Path.class)
                ? method.getAnnotationOfType(Path.class).value()
                : "";
        routes.add(verb + " " + normalize(base + sub));
      }
    }
    return routes;
  }

  private static String verb(JavaMethod method) {
    if (method.isAnnotatedWith(GET.class)) {
      return "GET";
    }
    if (method.isAnnotatedWith(POST.class)) {
      return "POST";
    }
    if (method.isAnnotatedWith(PUT.class)) {
      return "PUT";
    }
    if (method.isAnnotatedWith(PATCH.class)) {
      return "PATCH";
    }
    if (method.isAnnotatedWith(DELETE.class)) {
      return "DELETE";
    }
    return null;
  }

  private static String normalize(String path) {
    String clean = path.replaceAll("/+", "/");
    return clean.startsWith("/") ? clean : "/" + clean;
  }
}
