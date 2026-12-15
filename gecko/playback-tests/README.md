# SpeechReader JVM playback regression

This suite compiles the actual application sources `SpeechReader.java`, `SpeechText.java`, `SpeechConnection.java`, `SpeechTiming.java`, and `MiMoSpeech.java`. It does not copy or reimplement the playback state machine.

Run from the repository root on Windows:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\gecko\playback-tests\run.ps1
```

The execution policy option applies only to this child process; it does not change a saved machine/user policy. If your shell already allows local scripts, `& .\gecko\playback-tests\run.ps1` is sufficient.

Default prerequisites: JDK 21 at `C:\Program Files\Java\jdk-21` and the existing repository dependency `out/json-20240303.jar`. Override with `-JavaHome` and `-JsonJar`. There is no dependency download, Android SDK, emulator, device, user credential access, or external network request.

Build output goes to `out/playback-tests/classes`; per-case WAV fixtures go to `out/playback-tests/tmp` and are removed by fixture cleanup. No app files are changed by this runner.

## Test boundaries

- The `Handler` stub owns a manually flushed, virtual-time queue. `post()` never invokes inline, and delayed progress ticks run only after explicit clock advancement. This makes pause/prepare/receive races reproducible.
- The real reader submits its real synthesis code to a manually drained `ExecutorService`. HTTPS connections are process-local fakes producing JSON containing a minimal RIFF/WAVE header. Every HTTPS host except `playback.invalid` is rejected; HTTP opening is rejected. JVM-local file/jar handlers are allowed for class loading. No sockets are opened.
- Android `MediaPlayer` is passive: tests explicitly deliver preparation/completion/error callbacks through the main queue and control current-position milliseconds. It records starts, pauses, releases, source paths, and object identity. These tests cover reader lifecycle logic, not Android codec decoding, hardware latency, or actual sound output.
- `Context`, `AudioManager`, `Looper`, `Handler`, `Base64`, and `AssetManager` have minimal test doubles. Only `MiMoVoices` is replaced among related app helpers; its unrelated voice storage/design paths fail if invoked. `SpeechTiming` and `MiMoSpeech` remain real production classes.
- Reflection only replaces the executor, observes lifecycle fields, and injects late callbacks or an in-flight fake connection. The real `start`, `pause`, `resume`, `stop`, `receive`, `play`, `synthesize`, and highlight code executes unchanged.
- Asynchronous file cleanup is synchronized with a barrier on the real cleanup executor. Disconnect completion uses a latch on the fake connection; no timing sleeps are needed.

## Coverage

1. Pausing retains the exact prepared player, playback milliseconds, current/prefetched files, slot, request handle, and epoch.
2. Paused initial or prefetch WAV results enter the slot without playing; resume reuses them.
3. Prepare completion during pause does not start playback; resume before preparation waits.
4. Repeated pause/resume cycles do not duplicate pending or cached prefetch.
5. Segment completion consumes the already cached next WAV, including completion delivered while paused.
6. Stop releases and deletes retained resources, cancels a pending synthesis, dispatches asynchronous disconnect, clears highlight/timer, and rejects stale slot/epoch results.
7. An old queued response cannot fill a restarted session, and late prepare/completion cannot resurrect a stopped session.
8. Highlight ranges follow actual player-position milliseconds and global segment offsets, suppress duplicates, freeze while paused, and clear on stop/finish.
9. Initial and resume audio-focus denial remain retryable without rebuilding current audio; focus-loss pause is marshalled through the main queue.
10. Final natural completion cleans the last WAV, clears the range and progress timer, and signals finished once.

The runner exits nonzero on compile errors or the first failing assertion. Every scenario prints PASS and the final line gives scenario/assertion counts.
