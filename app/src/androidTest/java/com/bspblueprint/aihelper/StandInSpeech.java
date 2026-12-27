package com.bspblueprint.aihelper;

import android.content.ContextParams;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.speech.RecognitionService;
import android.speech.SpeechRecognizer;
import android.util.Log;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * Stands in for Google's speech to text on a test phone. It does what the property debug.thunai.speech says, step by step, with a comma between two steps:
 * w300 waits, s16000 reads so many samples, all reads the sound to its end, ready, begin and end tell that, p= is a partial result, r= the result with its
 * other readings after a |, and e2 an error. After a ; comes what it does for the next question. In Java, because this process has no Kotlin.
 */
public class StandInSpeech extends RecognitionService {
    private static int turn = 0;
    private static String before = "";
    private Handler work;
    private volatile int now = 0;

    @Override public void onCreate() { super.onCreate(); HandlerThread t = new HandlerThread("stand-in"); t.start(); work = new Handler(t.getLooper()); }

    @Override protected void onStartListening(Intent ask, Callback to) {
        final int me = ++now;
        // as Google's do: from Android 13 on, a service that doesn't say for whom it hears is refused the microphone
        if (Build.VERSION.SDK_INT >= 31) createContext(new ContextParams.Builder().setNextAttributionSource(to.getCallingAttributionSource()).build());
        final ParcelFileDescriptor sound = ask.getParcelableExtra("android.speech.extra.AUDIO_SOURCE");
        final String language = ask.getStringExtra("android.speech.extra.LANGUAGE");
        final ArrayList<String> hints = ask.getStringArrayListExtra("android.speech.extra.BIASING_STRINGS");
        work.post(() -> { try { run(me, sound, language, hints == null ? 0 : hints.size(), to); } catch (Exception e) { Log.w("StandIn", "stopped", e); } });
    }

    private void run(int me, ParcelFileDescriptor sound, String language, int hints, Callback to) throws Exception {
        String script = new BufferedReader(new InputStreamReader(new ProcessBuilder("getprop", "debug.thunai.speech").start().getInputStream())).readLine();
        if (!script.equals(before)) { before = script; turn = 0; }
        String[] turns = script.split(";");
        String steps = turns[Math.min(turn++, turns.length - 1)];
        long read = 0, loud = 0;
        try (InputStream in = sound == null ? null : new ParcelFileDescriptor.AutoCloseInputStream(sound)) {
            for (String s : steps.split(",")) {
                if (me != now) return;
                if (s.equals("ready")) to.readyForSpeech(new Bundle());
                else if (s.equals("begin")) to.beginningOfSpeech();
                else if (s.equals("end")) to.endOfSpeech();
                else if (s.startsWith("p=")) to.partialResults(words(s.substring(2)));
                else if (s.startsWith("r=")) to.results(words(s.substring(2).replace("$n", "" + read / 1600).replace("$l", loud > 0 ? "loud" : "silent").replace("$t", language).replace("$h", "" + hints)));
                else if (s.startsWith("w")) Thread.sleep(Long.parseLong(s.substring(1)));
                else if (s.equals("all") || s.startsWith("s")) {
                    long until = s.equals("all") ? Long.MAX_VALUE : read + Long.parseLong(s.substring(1));
                    byte[] b = new byte[3200];
                    while (read < until) {
                        int n = in.read(b); if (n < 0) break;
                        for (int i = 1; i < n; i += 2) if (Math.abs(b[i]) > 8) loud++;
                        read += n / 2;
                    }
                } else if (s.startsWith("e")) to.error(Integer.parseInt(s.substring(1)));
            }
        }
    }

    private static Bundle words(String s) { Bundle b = new Bundle(); b.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Arrays.asList(s.split("\\|")))); return b; }

    @Override protected void onCancel(Callback to) { now++; }
    @Override protected void onStopListening(Callback to) { now++; try { to.results(words("stopped")); } catch (RemoteException e) { Log.w("StandIn", e); } }
}
