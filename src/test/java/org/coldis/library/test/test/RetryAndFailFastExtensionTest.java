package org.coldis.library.test.test;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.coldis.library.test.TestWithRetryAndFailFast;
import org.coldis.library.test.failfast.FailFastExtension;
import org.coldis.library.test.retry.RetryExtension;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * Test for the retry and fail fast extension.
 */
@TestWithRetryAndFailFast
public class RetryAndFailFastExtensionTest {
  /**
   * Test retry.
   */
  @Test
  public void testRetry() {

    // Executes a fake test.
    final LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
      .selectors(DiscoverySelectors.selectClass(RetryAndFailFastExtensionRetryFakeTest.class))
      .configurationParameter("junit.jupiter.conditions.deactivate", "org.junit.jupiter.api.condition.DisabledCondition")
      .build();
    final Launcher launcher = LauncherFactory.create();
    final SummaryGeneratingListener listener = new SummaryGeneratingListener();
    launcher.registerTestExecutionListeners(listener);
    final Long testStartTime = System.currentTimeMillis();
    launcher.execute(request);
    final Long testFinishTime = System.currentTimeMillis();

    // Validates the test execution summary.
    Assertions.assertEquals(3, RetryAndFailFastExtensionRetryFakeTest.TEST1_RETRIES, "The test should have been tried 3 times.");
    Assertions.assertEquals(1, listener.getSummary().getTestsFoundCount());
    Assertions.assertEquals(1, listener.getSummary().getTestsSucceededCount());
    Assertions.assertEquals(0, listener.getSummary().getTotalFailureCount());
    Assertions.assertTrue((testFinishTime - testStartTime) > (RetryExtension.FIXED_DELAY_BEFORE_NEXT_ATTEMPT * 3L));
  }

  /**
   * Test that a retried test's @AfterEach runs before the next attempt's @BeforeEach, so state a
   * @BeforeEach saves and its @AfterEach restores ends at its original value.
   */
  @Test
  public void testRetryRestoresStateBetweenAttempts() {

    // Executes a fake test that changes shared state in @BeforeEach and fails once.
    final LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
      .selectors(DiscoverySelectors.selectClass(RetryAndFailFastExtensionLifecycleFakeTest.class))
      .build();
    final Launcher launcher = LauncherFactory.create();
    final SummaryGeneratingListener listener = new SummaryGeneratingListener();
    launcher.registerTestExecutionListeners(listener);
    launcher.execute(request);

    // Validates the test passed on its second run and left the state as it found it.
    Assertions.assertEquals(2, RetryAndFailFastExtensionLifecycleFakeTest.RUNS);
    Assertions.assertEquals(1, listener.getSummary().getTestsSucceededCount());
    Assertions.assertEquals(RetryAndFailFastExtensionLifecycleFakeTest.CONFIGURED, RetryAndFailFastExtensionLifecycleFakeTest.STATE,
        "The retried attempt's @BeforeEach saw the state the failed attempt left behind.");
    Assertions.assertEquals(List.of("before", "test", "after", "before", "test", "after"), RetryAndFailFastExtensionLifecycleFakeTest.CALLS,
        "Each attempt should run @BeforeEach, the test and @AfterEach, in that order.");
  }

  /**
   * Test that an aborted test (Assumptions) is not retried.
   */
  @Test
  public void testAbortIsNotRetried() {

    // Executes a fake test that aborts on every run.
    final LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
      .selectors(DiscoverySelectors.selectClass(RetryAndFailFastExtensionAbortFakeTest.class))
      .build();
    final Launcher launcher = LauncherFactory.create();
    final SummaryGeneratingListener listener = new SummaryGeneratingListener();
    launcher.registerTestExecutionListeners(listener);
    launcher.execute(request);

    // Validates the test ran once and ended aborted, not failed.
    Assertions.assertEquals(1, RetryAndFailFastExtensionAbortFakeTest.ABORT_RUNS, "The aborted test should have run once.");
    Assertions.assertEquals(1, listener.getSummary().getTestsAbortedCount());
    Assertions.assertEquals(0, listener.getSummary().getTotalFailureCount());
  }

  /**
   * Test that an abort on a retry attempt does not end the retries after a real failure.
   */
  @Test
  public void testAbortOnRetryDoesNotEndRetries() {

    // Executes a fake test that fails, then aborts, then passes.
    final LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
      .selectors(DiscoverySelectors.selectClass(RetryAndFailFastExtensionAbortOnRetryFakeTest.class))
      .build();
    final Launcher launcher = LauncherFactory.create();
    final SummaryGeneratingListener listener = new SummaryGeneratingListener();
    launcher.registerTestExecutionListeners(listener);
    launcher.execute(request);

    // Validates the test kept retrying past the abort and ended succeeded, not skipped.
    Assertions.assertEquals(3, RetryAndFailFastExtensionAbortOnRetryFakeTest.RUNS, "The test should have been tried 3 times.");
    Assertions.assertEquals(1, listener.getSummary().getTestsSucceededCount());
    Assertions.assertEquals(0, listener.getSummary().getTestsAbortedCount());
    Assertions.assertEquals(0, listener.getSummary().getTotalFailureCount());
  }

  /**
   * Test that an abort on the last attempt does not turn a real failure into a skip.
   */
  @Test
  public void testAbortOnLastAttemptReportsFailure() {

    // Executes a fake test that fails on every attempt but the last, which aborts.
    final LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
      .selectors(DiscoverySelectors.selectClass(RetryAndFailFastExtensionAbortOnLastAttemptFakeTest.class))
      .configurationParameter("junit.jupiter.conditions.deactivate", "org.junit.jupiter.engine.extension.DisabledCondition")
      .build();
    final Launcher launcher = LauncherFactory.create();
    final SummaryGeneratingListener listener = new SummaryGeneratingListener();
    launcher.registerTestExecutionListeners(listener);
    launcher.execute(request);

    // Validates the test ran every attempt and ended failed, not skipped.
    Assertions.assertEquals(RetryExtension.getMaxAttempts(), RetryAndFailFastExtensionAbortOnLastAttemptFakeTest.RUNS);
    Assertions.assertEquals(1, listener.getSummary().getTotalFailureCount());
    Assertions.assertEquals(0, listener.getSummary().getTestsAbortedCount());
    Assertions.assertFalse(FailFastExtension.hasFailed(), "The fake test's failure must not set the fail-fast flag.");
  }
  /**
   * Test that each attempt of a retried test is logged with how long its test method ran, without the
   * wait between attempts or the @BeforeEach.
   */
  @Test
  public void testAttemptLog() {

    // Captures the extension's log while a fake test fails slowly, then passes quickly.
    final Logger logger = (Logger) LoggerFactory.getLogger(RetryExtension.class);
    final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    final LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
      .selectors(DiscoverySelectors.selectClass(RetryAndFailFastExtensionAttemptLogFakeTest.class))
      .build();
    final Launcher launcher = LauncherFactory.create();
    final SummaryGeneratingListener listener = new SummaryGeneratingListener();
    launcher.registerTestExecutionListeners(listener);
    try {
      launcher.execute(request);
    }
    finally {
      logger.detachAppender(appender);
    }

    // Validates one line per attempt, each timing only its test method.
    final String testName = RetryAndFailFastExtensionAttemptLogFakeTest.class.getName() + ".failSlowlyThenPassQuickly";
    final Pattern attemptLine = Pattern.compile("Attempt (\\d+) of \\d+ for " + Pattern.quote(testName) + " (passed|failed) in (\\d+) ms(.*)");
    final List<Matcher> attempts = appender.list.stream().map(event -> attemptLine.matcher(event.getFormattedMessage())).filter(Matcher::matches)
      .toList();
    Assertions.assertEquals(1, listener.getSummary().getTestsSucceededCount());
    Assertions.assertEquals(2, attempts.size(), "Each attempt should be logged once.");
    Assertions.assertEquals("1", attempts.get(0).group(1));
    Assertions.assertEquals("failed", attempts.get(0).group(2));
    Assertions.assertTrue(attempts.get(0).group(4).matches(" at RetryAndFailFastExtensionAttemptLogFakeTest\\.java:\\d+: java\\.lang\\.IllegalStateException"),
      attempts.get(0).group(4));
    Assertions.assertEquals("2", attempts.get(1).group(1));
    Assertions.assertEquals("passed", attempts.get(1).group(2));
    Assertions.assertEquals("", attempts.get(1).group(4));
    final long firstMillis = Long.parseLong(attempts.get(0).group(3));
    final long secondMillis = Long.parseLong(attempts.get(1).group(3));
    Assertions.assertTrue((firstMillis >= RetryAndFailFastExtensionAttemptLogFakeTest.FIRST_ATTEMPT_MILLIS)
        && (firstMillis < (RetryAndFailFastExtensionAttemptLogFakeTest.FIRST_ATTEMPT_MILLIS + RetryAndFailFastExtensionAttemptLogFakeTest.BEFORE_EACH_MILLIS)),
      "The first attempt should time only its test method: " + firstMillis + " ms.");
    Assertions.assertTrue((secondMillis >= RetryAndFailFastExtensionAttemptLogFakeTest.SECOND_ATTEMPT_MILLIS)
        && (secondMillis < (RetryAndFailFastExtensionAttemptLogFakeTest.SECOND_ATTEMPT_MILLIS + RetryAndFailFastExtensionAttemptLogFakeTest.BEFORE_EACH_MILLIS)),
      "The second attempt should time only its test method, not the wait or the @BeforeEach: " + secondMillis + " ms.");
  }
}
