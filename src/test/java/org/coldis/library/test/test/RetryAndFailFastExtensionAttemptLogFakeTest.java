package org.coldis.library.test.test;

import org.coldis.library.test.TestWithRetryAndFailFast;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test whose first attempt runs longer than its second and fails, for the attempt log of the retry extension.
 */
@TestWithRetryAndFailFast
public class RetryAndFailFastExtensionAttemptLogFakeTest {

  /**
   * How long the failing first attempt runs (ms).
   */
  public static final Long FIRST_ATTEMPT_MILLIS = 400L;

  /**
   * How long the passing second attempt runs (ms).
   */
  public static final Long SECOND_ATTEMPT_MILLIS = 100L;

  /**
   * How long each @BeforeEach runs (ms), which the attempt log leaves out.
   */
  public static final Long BEFORE_EACH_MILLIS = 300L;

  /**
   * Test runs.
   */
  public static Integer RUNS = 0;

  /**
   * Setup.
   */
  @BeforeAll
  public static void setup() {
    RetryAndFailFastExtensionAttemptLogFakeTest.RUNS = 0;
  }

  /**
   * Slow setup, outside the test method.
   *
   * @throws InterruptedException If interrupted.
   */
  @BeforeEach
  public void slowSetup() throws InterruptedException {
    Thread.sleep(RetryAndFailFastExtensionAttemptLogFakeTest.BEFORE_EACH_MILLIS);
  }

  /**
   * Fails slowly once, then passes quickly.
   *
   * @throws InterruptedException If interrupted.
   */
  @Test
  public void failSlowlyThenPassQuickly() throws InterruptedException {
    RetryAndFailFastExtensionAttemptLogFakeTest.RUNS++;
    if (RetryAndFailFastExtensionAttemptLogFakeTest.RUNS == 1) {
      Thread.sleep(RetryAndFailFastExtensionAttemptLogFakeTest.FIRST_ATTEMPT_MILLIS);
      throw new IllegalStateException("Fake test failure, retrying...");
    }
    Thread.sleep(RetryAndFailFastExtensionAttemptLogFakeTest.SECOND_ATTEMPT_MILLIS);
  }
}
