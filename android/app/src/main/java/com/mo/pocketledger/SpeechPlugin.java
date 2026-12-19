package com.mo.pocketledger;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.speech.RecognizerIntent;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.util.ArrayList;
import java.util.Locale;

/**
 * 系统语音输入。
 *
 * 网页的 Web Speech API 在国行安卓上依赖 Google 语音服务，没 GMS 就报 network。
 * 这里走 Android 原生 RecognizerIntent，由厂商/输入法自带的识别服务接管
 * （一加、百度输入法、讯飞等），不依赖 Google Play 服务。
 *
 * 前端：原生 App 里优先调这个插件；没有系统识别器时前端自己回退到 Web Speech API。
 */
@CapacitorPlugin(name = "Speech")
public class SpeechPlugin extends Plugin {

    @PluginMethod
    public void listen(PluginCall call) {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "说一句，记一笔");
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            startActivityForResult(call, intent, "handleSpeechResult");
        } catch (ActivityNotFoundException e) {
            call.reject("系统没有语音识别应用");
        } catch (Exception e) {
            call.reject("语音启动失败: " + e.getMessage());
        }
    }

    @ActivityCallback
    private void handleSpeechResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        Intent data = result.getData();
        if (result.getResultCode() == Activity.RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
                JSObject ret = new JSObject();
                ret.put("text", matches.get(0));
                call.resolve(ret);
                return;
            }
        }
        call.reject("没听清或取消了");
    }
}
