package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.ObjectMapper;

class MergePatchTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  // The fifteen test cases of RFC 7396, Appendix A: original, patch, result.
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          {"a":"b"}            | {"a":"c"}                   | {"a":"c"}
          {"a":"b"}            | {"b":"c"}                   | {"a":"b","b":"c"}
          {"a":"b"}            | {"a":null}                  | {}
          {"a":"b","b":"c"}    | {"a":null}                  | {"b":"c"}
          {"a":["b"]}          | {"a":"c"}                   | {"a":"c"}
          {"a":"c"}            | {"a":["b"]}                 | {"a":["b"]}
          {"a": {"b": "c"}}    | {"a": {"b": "d","c": null}} | {"a": {"b": "d"}}
          {"a": [{"b":"c"}]}   | {"a": [1]}                  | {"a": [1]}
          ["a","b"]            | ["c","d"]                   | ["c","d"]
          {"a":"b"}            | ["c"]                       | ["c"]
          {"a":"foo"}          | null                        | null
          {"a":"foo"}          | "bar"                       | "bar"
          {"e":null}           | {"a":1}                     | {"e":null,"a":1}
          [1,2]                | {"a":"b","c":null}          | {"a":"b"}
          {}                   | {"a":{"bb":{"ccc":null}}}   | {"a":{"bb":{}}}
          """)
  @Req("F-13")
  void mergesEachExampleOfRfc7396AppendixA(String original, String patch, String result) {
    assertThat(MergePatch.apply(MAPPER.readTree(original), MAPPER.readTree(patch)))
        .isEqualTo(MAPPER.readTree(result));
  }
}
