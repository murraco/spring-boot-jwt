package murraco.security;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/** Reports an unusable signing secret in Boot's startup failure summary instead of a stack trace. */
public class InvalidSigningSecretFailureAnalyzer extends AbstractFailureAnalyzer<InvalidSigningSecretException> {

  @Override
  protected FailureAnalysis analyze(Throwable rootFailure, InvalidSigningSecretException cause) {
    return new FailureAnalysis(cause.getDescription(), cause.getAction(), cause);
  }

}
