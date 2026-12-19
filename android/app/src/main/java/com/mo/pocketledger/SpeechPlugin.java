package com.mo.pocketledger;

import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.util.ArrayList;

/**
 * 系统语音识别。
 *
 * 用 SpeechRecognizer 直接绑定系统的 RecognitionService，而不是
 * RecognizerIntent 去启动 Activity——后者在 targetSdk 30+ 受包可见性限制，
 * 之前 <queries> 的 action 写成了 Service 而非 Activity，导致
 * ActivityNotFoundException（用户看到「手机没装语音输入」）。
 *
 * SpeechRecognizer 走厂商/输入法自带的识别引擎，不依赖 Google Play 服务，
 * 一加、小米等国行机型可用。
 */
@CapacitorPlugin(name = "Speech")
public class SpeechPlugin extends Plugin {

    private SpeechRecognizer recognizer;

    @PluginMethod
    public void listen(final PluginCall call) {
        // 异步回调，保活到 resolve/reject
        call.setKeepAlive(true);
        getActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {
                // 极少数机型真的一个识别引擎都没有——明确回报，前端引导装输入法
                if (!SpeechRecognizer.isRecognitionAvailable(getContext())) {
                    call.reject("NO_RECOGNIZER");
                    return;
                }
                try {
                    release();
                    recognizer = SpeechRecognizer.createSpeechRecognizer(getContext());
                    recognizer.setRecognitionListener(new Listener(call));
                    Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN");
                    i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
                    i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
                    recognizer.startListening(i);
                } catch (Exception e) {
                    call.reject("START_FAILED: " + e.getMessage());
                }
            }
        });
    }

    private void release() {
        if (recognizer != null) {
            try { recognizer.destroy(); } catch (Exception ignored) {}
            recognizer = null;
        }
    }

    private static class Listener implements RecognitionListener {
        private final PluginCall call;
        private boolean done = false;

        Listener(PluginCall call) { this.call = call; }

        private void ok(String text) {
            if (done) return;
            done = true;
            JSObject ret = new JSObject();
            ret.put("text", text == null ? "" : text);
            call.resolve(ret);
        }
        private void fail(String msg) {
            if (done) return;
            done = true;
            call.reject(msg);
        }

        @Override public void onReadyForSpeech(Bundle params) {}
        @Override public void onBeginningOfSpeech() {}
        @Override public void onRmsChanged(float rmsdB) {}
        @Override public void onBufferReceived(byte[] buffer) {}
        @Override public void onEndOfSpeech() {}
        @Override public void onError(int error) {
            String msg;
            switch (error) {
                case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: msg = "NO_PERMISSION"; break;
                case SpeechRecognizer.ERROR_NO_MATCH:
                case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: msg = "NO_MATCH"; break;
                case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: msg = "BUSY"; break;
                default: msg = "SPEECH_ERROR_" + error;
            }
            fail(msg);
        }
        @Override public void onResults(Bundle results) {
            ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            ok(matches != null && !matches.isEmpty() ? matches.get(0) : "");
        }
        @Override public void onPartialResults(Bundle partialResults) {}
        @Override public void onEvent(int eventType, Bundle params) {}
    }
}
