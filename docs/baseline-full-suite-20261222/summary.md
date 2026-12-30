# Full Debug unit-test rerun (2026-12-22)

Command: `:app:testDebugUnitTest` with a 2 GiB Gradle test-worker heap.

tests: 2175, failures: 26, errors: 0, skipped: 56, passed: 2093

Skipped tests are not counted as passes.

## Failures

- `io.github.mangi.eta.agent.phone.NativeDownloadsCompatibilityTest.percentAndUnderscoreRemainLiteralAndProbeNeverReadsRows[27]` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)
- `io.github.mangi.eta.agent.phone.NativeDownloadsCompatibilityTest.keywordFilteringUsesBoundedSourceOffsetsAndPreservesOutputFields[27]` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)
- `io.github.mangi.eta.agent.phone.NativeDownloadsCompatibilityTest.scanLimitDoesNotHideUnvisitedMatchesOrClaimTheSearchIsComplete[27]` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)
- `io.github.mangi.eta.agent.runtime.AgentHistoryRetentionTest.missingChunkFailsInsteadOfReturningEmptyHistory` — java.lang.AssertionError: expected java.lang.Exception to be thrown, but nothing was thrown
- `io.github.mangi.eta.agent.terminal.AlpineEnvironmentInstallerTest.apkMirrorScriptIsValidPosixShell` — java.io.IOException: Cannot run program "sh": CreateProcess error=2, 系统找不到指定的文件。
- `io.github.mangi.eta.agent.terminal.DetachedTaskSupervisorTest.stopCleansRecordOfDeadTask` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.OneShotShellTest.earlyFailureKeepsExitCodeAndStderrWhenInputPipeCloses` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.OneShotShellTest.transfersInputLargerThanPipeCapacityWithoutTruncation` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.OneShotShellTest.blockedInputKeepsTimeoutResult` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.OneShotShellTest.commandWithoutInputCanExitImmediately` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.OneShotShellTest.earlySuccessDoesNotHideIncompleteInput` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.sessionLimitIsEnforced` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.execStreamsOutputBeforeCompletion` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.sessionsCoexistAndKeepIndependentState` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.nonZeroExitCodeIsReported` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.stopSessionTerminatesLongCommand` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.statusMarkerIsNotLeakedToOutput` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.exitCommandClosesSessionAndReopenWorks` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.stopSessionOnlyTerminatesTargetSession` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.interactiveCommandReadsStdinInputWithoutEatingStatusMarker` — java.lang.RuntimeException: Method w in android.util.Log not mocked. See https://developer.android.com/r/studio-ui/build/not-mocked for details.
- `io.github.mangi.eta.agent.tool.StructuredDeviceCompatibilityTest.oreoDiskstatsUsesCombinedSizesWithoutInventingDataBytes[27]` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)
- `io.github.mangi.eta.agent.tool.StructuredDeviceCompatibilityTest.disconnectedOreoListenerReportsConnectionStateWithoutTryingShell` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)
- `io.github.mangi.eta.agent.tool.StructuredDeviceCompatibilityTest.oreoWithoutListenerReportsMissingAccessWithoutTryingUnsupportedShell` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)
- `io.github.mangi.eta.agent.tool.StructuredDeviceCompatibilityTest.malformedOrIncompleteStatisticsNeverBecomeZeroSizedApps[27]` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)
- `io.github.mangi.eta.agent.tool.StructuredDeviceCompatibilityTest.newerDiskstatsPreservesBreakdownAndCountsCacheOnce[27]` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)
- `io.github.mangi.eta.agent.tool.StructuredDeviceCompatibilityTest.rootedDeviceUsesAuthorizedListenerWithoutExecutingShell[27]` — java.io.FileNotFoundException: \proc\self\cmdline (系统找不到指定的路径。)

## Skips

- `io.github.mangi.eta.agent.device.AgentFileReferenceGatewayTest.appReadableFilesAndDirectoriesNeverAskForRoot` — org.junit.AssumptionViolatedException: Absolute app paths use Unix syntax on Android
- `io.github.mangi.eta.agent.runtime.AgentHistoryRetentionTest.incorrectDescriptorLengthIsRejectedAndClosed` — org.junit.AssumptionViolatedException: Android descriptor transfers require unlinking an open file
- `io.github.mangi.eta.agent.runtime.AgentHistoryRetentionTest.largeRequestsAndResultsUseDescriptorsAndPreserveSummaryMetadata` — org.junit.AssumptionViolatedException: Android descriptor transfers require unlinking an open file
- `io.github.mangi.eta.agent.terminal.AgentFileOperationsTest.atomicOverwriteRetainsExistingPosixPermissions` — org.junit.AssumptionViolatedException: POSIX file permissions are required
- `io.github.mangi.eta.agent.terminal.BackgroundCommandRecoveryTest.restoredInterruptedOutcomeRequiresExitReceiptAndDoesNotOverrideExplicitStop` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.BackgroundCommandRecoveryTest.retainedProcessCannotBeCompletedByAnOwnershipProbe` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.BackgroundCommandRecoveryTest.androidTreeLauncherExecsWithVerifiableOwnershipAndWaitsForRealExit` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.BackgroundTerminalJobsTest.workingDirectoryFailureIsPreservedInTheLog` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.BackgroundTerminalJobsTest.fastCommandsKeepTheirResultsAndNotifyOnce` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.BackgroundTerminalJobsTest.failureTimeoutAndStopRemainDistinguishable` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.BackgroundTerminalJobsTest.cancellingOrTimingOutTheWaitDoesNotStopTheCommand` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.BackgroundTerminalJobsTest.fullOutputSurvivesPreviewTruncationAndHostRecreation` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.BackgroundTerminalJobsTest.commandContinuesAfterReplyAndItsResultIsVisibleToTheNextRun` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.DebianAptRecoveryTest.inconsistentStateAfterInstallIsNotReportedAsSuccessOrRetriedWithAnotherMirror` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.DebianAptRecoveryTest.downloadFailureWithHealthyPackagesStillUsesTheOfficialFallback` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.DebianAptRecoveryTest.failedRepairStopsBeforeInstallingRequestedPackagesOrSwitchingMirrors` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.DebianAptRecoveryTest.brokenDependenciesAreDetectedEvenWithAnEmptyAudit` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.DebianAptRecoveryTest.pendingConfigurationCanCompleteWithoutDependencyRepair` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.DebianAptRecoveryTest.interruptedInstallIsRecoverableOnRetry` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.DebianAptRecoveryTest.healthyPackagesDoNotNeedRecovery` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.DebianEnvironmentInstallerTest.aptMirrorScriptIsValidPosixShell` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.DetachedTaskSupervisorTest.startedTaskKeepsRunningAfterLauncherExits` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.DetachedTaskSupervisorTest.stopWithMismatchedTokenDoesNotSignalProcess` — org.junit.AssumptionViolatedException: /proc is required for token verification
- `io.github.mangi.eta.agent.terminal.DetachedTaskSupervisorTest.runningTaskIsAdoptedByNewSupervisorInstance` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.DetachedTaskSupervisorTest.logsRemainReadableAfterTaskExits` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.DetachedTaskSupervisorTest.rejectsStartBeyondCapacity` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.FileToolIntegrationTest.fileAndCommandDefaultsUseTheSameWorkspace` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.FileToolIntegrationTest.explicitUserFilesKeepUtf8PaginationAndRejectStaleEditsWithRootAvailable` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.FileToolIntegrationTest.confirmedRootIsUsedByDefaultWithoutRetryingAsApp` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.FileToolIntegrationTest.unsupportedReferencesAndRevokedRootDoNotRunFileCommands` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.ProotCommandBuilderTest.missingNativeComponentsFailBeforeGuestLaunch` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.ProotCommandBuilderTest.packagedExecutableReceivesQuotedGuestArgumentsAndPrivateLoader` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.ProotCommandBuilderTest.publicSharesRequireExplicitAndroidStorageGrant` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootlessTerminalAccessTest.fileToolsWriteAndReadAccessiblePathsOutsideWorkspace` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootlessTerminalAccessTest.ordinaryReadsReportOffsetsForTheReturnedChunk` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootlessTerminalAccessTest.ordinaryFileReadFollowsAccessibleLinksOutsideWorkspace` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootlessTerminalAccessTest.ordinaryCommandUsesAppIdentityWithoutGrant` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerCancellationTest.interruptAllStopsDescendantProcess` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerCancellationTest.completedBackgroundJobCleansGrandchildProcess` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerCancellationTest.interruptAllStopsSynchronousCommandWithoutWaitingForTimeout` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerTest.outputJustOverDisplayLimitIsMarkedTruncated` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerTest.longCommandsCanWriteFiles` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerTest.oneShotReturnsObservedRuntimeWithoutMixingMetadataIntoOutput` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerTest.sessionExecUsesStoredEnvironmentDespiteRedundantArguments` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerTest.sessionExecKeepsShellEnvironment` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerTest.terminalExecAcceptsExtraFieldsAndUsesExecutionDefaults` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerTest.stoppingBackgroundJobDoesNotCloseTerminalSession` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.RootShellTerminalControllerTest.terminalLogsDoNotContainCommandOrWorkingDirectory` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.ShellFileToolBackendTest.resolvePreservesQuotedPathsAndUsesEnvironmentHome` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.ShellFileToolBackendTest.writesCheckHashBeforeRedirectionAndKeepReplacementOutOfScript` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.ShellFileToolBackendTest.batchedStatScriptKeepsNewlinesAndQuotesOutOfRecordFraming` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.ShellFileToolBackendTest.statPassesRealNewlineFormatAndPathAsSeparateLiteralArguments` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.terminal.ShellProcessSupervisorTest.interactiveRootConsoleAvoidsBusyBoxAshWithSigwinchBug` — org.junit.AssumptionViolatedException: POSIX sh is required
- `io.github.mangi.eta.agent.terminal.TerminalPrivateStorageTest.ordinaryDirectoriesCanBeCreatedWhenLegacyParentIsNotWritable` — org.junit.AssumptionViolatedException: Unix directory permissions are required
- `io.github.mangi.eta.agent.terminal.UserTerminalControllerTest.sessionKeepsCwdAndEnvironmentAcrossExec` — org.junit.AssumptionViolatedException: Linux process integration requires /proc and native Unix paths
- `io.github.mangi.eta.agent.voice.EtaWaveShaderTest.effectCompilesWithAndroidShaderCompiler` — org.junit.AssumptionViolatedException: Native test runtime lacks child shader support: got: <java.lang.IllegalArgumentException: error: 1: cannot swizzle value of type 'shader' 1 error >, expected: null
