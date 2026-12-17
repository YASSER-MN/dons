package fr.uca.dons.support;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.awaitility.Awaitility;

/** The packaged JAR, run by {@code java -jar} with no argument in a process of its own. */
public final class PackagedApplication implements AutoCloseable {

  public static final Path JAR = Path.of("target", "dons.jar");

  public record Exit(int code, String output) {}

  private static final Duration LIMIT = Duration.ofSeconds(60);
  private static final Pattern STARTED = Pattern.compile("Tomcat started on port (\\d+)");

  private final Process process;
  private final CompletableFuture<Integer> port = new CompletableFuture<>();
  private final CompletableFuture<String> output = new CompletableFuture<>();

  private PackagedApplication(Process process) {
    this.process = process;
  }

  /** The caller closes the application, which stops the process. */
  public static PackagedApplication run(Map<String, String> variables) {
    String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    ProcessBuilder builder =
        new ProcessBuilder(java, "-jar", JAR.toString()).redirectErrorStream(true);
    // A setting of the machine that runs the build must not reach the application under test.
    builder
        .environment()
        .keySet()
        .removeIf(name -> name.startsWith("DONS_") || name.startsWith("SPRING_"));
    builder.environment().put("SERVER_PORT", "0");
    builder.environment().putAll(variables);
    try {
      PackagedApplication application = new PackagedApplication(builder.start());
      Thread.ofVirtual().start(application::readOutput);
      return application;
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  /**
   * Waits until the health is UP. Tomcat listens before the application is ready, and the health
   * answers 503 until then.
   */
  public Http http(Contract contract) {
    Http http = new Http(await(port), contract);
    Awaitility.await().atMost(LIMIT).until(() -> http.get(contract.health()).code() == 200);
    return http;
  }

  /** Waits until the process ends by itself. */
  public Exit exit() {
    String written = await(output);
    return new Exit(await(process.onExit()).exitValue(), written);
  }

  @Override
  public void close() {
    process.destroyForcibly().onExit().join();
  }

  private void readOutput() {
    StringBuilder written = new StringBuilder();
    try (BufferedReader reader = process.inputReader()) {
      String line;
      while ((line = reader.readLine()) != null) {
        written.append(line).append('\n');
        Matcher started = STARTED.matcher(line);
        if (started.find()) {
          port.complete(Integer.valueOf(started.group(1)));
        }
      }
    } catch (IOException closed) {
      written.append(closed);
    }
    port.completeExceptionally(new IllegalStateException("No port in the output:\n" + written));
    output.complete(written.toString());
  }

  private static <T> T await(CompletableFuture<T> result) {
    try {
      return result.get(LIMIT.toSeconds(), TimeUnit.SECONDS);
    } catch (ExecutionException | TimeoutException failure) {
      throw new AssertionError("The packaged application gave no answer.", failure);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new AssertionError("Interrupted.", interrupted);
    }
  }
}
