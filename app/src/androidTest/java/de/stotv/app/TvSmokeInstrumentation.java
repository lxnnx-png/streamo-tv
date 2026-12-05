package de.stotv.app;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.WebView;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.Base64;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import org.json.JSONObject;
import java.lang.reflect.Field;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Offline functional test of the real Activity, WebView and remote key dispatch. */
public final class TvSmokeInstrumentation extends Instrumentation {
    private MainActivity activity;
    private WebView web;
    private int assertions;
    private int fixtureSequence;

    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments); start(); }
    private void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
    private String eval(String code) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> value = new AtomicReference<>();
        runOnMainSync(() -> web.evaluateJavascript(code, result -> { value.set(result); latch.countDown(); }));
        if (!latch.await(15, TimeUnit.SECONDS)) throw new AssertionError("WebView callback timed out");
        return value.get();
    }
    private void waitFor(String expression, String expected) throws Exception {
        long deadline = SystemClock.uptimeMillis() + 25000;
        while (SystemClock.uptimeMillis() < deadline) {
            if (expected.equals(eval(expression))) return;
            SystemClock.sleep(100);
        }
        throw new AssertionError("Timed out: " + expression + " expected " + expected + " got " + eval(expression));
    }
    private void key(int key) { sendKeyDownUpSync(key); waitForIdleSync(); SystemClock.sleep(180); }

    private void waitForActivityFocus() throws Exception {
        long deadline=SystemClock.uptimeMillis()+45000;
        while(SystemClock.uptimeMillis()<deadline) {
            CountDownLatch latch=new CountDownLatch(1);
            AtomicReference<Boolean> focused=new AtomicReference<>(false);
            activity.runOnUiThread(() -> {focused.set(activity.hasWindowFocus());latch.countDown();});
            if(!latch.await(5,TimeUnit.SECONDS))throw new AssertionError("Activity UI thread is not responding");
            if(focused.get())return;
            SystemClock.sleep(150);
        }
        throw new AssertionError("Activity did not receive window focus; check emulator system dialogs");
    }

    private Object field(String name) throws Exception {
        Field f = MainActivity.class.getDeclaredField(name); f.setAccessible(true); return f.get(activity);
    }
    private void holdOk() {
        sendKeySync(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER));
        SystemClock.sleep(1000);
        sendKeySync(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER));
        waitForIdleSync();
    }
    private void tapElement(String id) throws Exception {
        JSONObject r = new JSONObject(eval("(function(){var r=document.getElementById("
                + JSONObject.quote(id) + ").getBoundingClientRect();return {x:r.left+r.width/2,y:r.top+r.height/2,w:innerWidth,h:innerHeight}})()"));
        float x = (float)(r.getDouble("x") * web.getWidth()/r.getDouble("w"));
        float y = (float)(r.getDouble("y") * web.getHeight()/r.getDouble("h"));
        runOnMainSync(() -> {
            long now = SystemClock.uptimeMillis();
            android.view.MotionEvent down = android.view.MotionEvent.obtain(now,now,0,x,y,0);
            android.view.MotionEvent up = android.view.MotionEvent.obtain(now,now+50,1,x,y,0);
            web.dispatchTouchEvent(down); web.dispatchTouchEvent(up); down.recycle(); up.recycle();
        });
    }
    private void load(String html) throws Exception {
        String title="Media Fixture "+(++fixtureSequence);
        String document=html.replace("<title>Media Fixture</title>","<title>"+title+"</title>");
        runOnMainSync(() -> { web.stopLoading(); web.loadDataWithBaseURL(UrlPolicy.HOME,document,"text/html","UTF-8",null); web.requestFocus(); });
        waitFor("document.title === "+JSONObject.quote(title)+" && !!window.__tvPlayer", "true");
    }
    private String media(String name) throws Exception {
        try (InputStream in=getContext().getAssets().open(name); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buf=new byte[4096]; int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
            return "data:video/mp4;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
        }
    }
    private boolean color(int rgb, int expected) {
        int r=Color.red(rgb),g=Color.green(rgb),b=Color.blue(rgb);
        if(expected==0)return r>110 && r>g+65 && r>b+65;
        if(expected==1)return g>110 && g>r+65 && g>b+65;
        if(expected==2)return b>110 && b>r+65 && b>g+65;
        return r>110 && g>110 && r>b+65 && g>b+65;
    }
    private void picture(String name, double left, double top, double width, double height, double aspect) throws Exception {
        // Letterbox with contain, then verify all four colored corners of the decoded frame.
        double imageWidth=width,imageHeight=width/aspect;
        if(imageHeight>height){imageHeight=height;imageWidth=height*aspect;}
        double x=left+(width-imageWidth)/2,y=top+(height-imageHeight)/2;
        long deadline=SystemClock.uptimeMillis()+20000;
        Bitmap shot=null; boolean match=false;
        do {
            if(shot!=null)shot.recycle();
            shot=getUiAutomation().takeScreenshot();
            if(shot!=null) {
                match=color(shot.getPixel((int)(x+imageWidth*.08),(int)(y+imageHeight*.18)),0)
                    &&color(shot.getPixel((int)(x+imageWidth*.92),(int)(y+imageHeight*.18)),1)
                    &&color(shot.getPixel((int)(x+imageWidth*.08),(int)(y+imageHeight*.81)),2)
                    &&color(shot.getPixel((int)(x+imageWidth*.92),(int)(y+imageHeight*.81)),3);
                if(imageWidth<width-4) {
                    match=match && !color(shot.getPixel((int)(left+width*.03),(int)(y+imageHeight*.18)),0)
                        && !color(shot.getPixel((int)(left+width*.97),(int)(y+imageHeight*.18)),1);
                }
                if(imageHeight<height-4) {
                    match=match && !color(shot.getPixel((int)(x+imageWidth*.08),(int)(top+height*.03)),0)
                        && !color(shot.getPixel((int)(x+imageWidth*.08),(int)(top+height*.97)),2);
                }
            }
            if(!match)SystemClock.sleep(400);
        } while(!match && SystemClock.uptimeMillis()<deadline);
        if(shot!=null) {
            try(FileOutputStream out=getTargetContext().openFileOutput(name+".png",0)){shot.compress(Bitmap.CompressFormat.PNG,100,out);}
            shot.recycle();
        }
        check(match,"Decoded video corners visible without cropping: "+name);
    }
    private void inlinePicture(String id,String name,double aspect) throws Exception {
        String code="(function(){var r=document.getElementById("+JSONObject.quote(id)+").getBoundingClientRect();return {x:r.left,y:r.top,w:r.width,h:r.height,vw:innerWidth,vh:innerHeight}})()";
        JSONObject r=new JSONObject(eval(code));
        int[] origin=new int[2]; runOnMainSync(()->web.getLocationOnScreen(origin));
        double sx=web.getWidth()/r.getDouble("vw"),sy=web.getHeight()/r.getDouble("vh");
        picture(name,origin[0]+r.getDouble("x")*sx,origin[1]+r.getDouble("y")*sy,r.getDouble("w")*sx,r.getDouble("h")*sy,aspect);
    }
    private void waitNative(boolean active) throws Exception {
        long deadline=SystemClock.uptimeMillis()+20000;
        while(SystemClock.uptimeMillis()<deadline) {
            if((field("fullScreen")!=null)==active) {
                View root=(View)field("root"),host=(View)field("fullScreenHost");
                if(!active || (host.getWidth()==root.getWidth() && host.getHeight()==root.getHeight()
                        && root.getWidth()>0 && host.getVisibility()==View.VISIBLE))return;
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("Native fullscreen state/layout not ready: "+active);
    }
    private void video(String clip,double aspect) throws Exception {
        load("<!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'><title>Media Fixture</title>"
            +"<style>body{margin:0;background:#243648}video{position:absolute;left:40px;top:100px;width:640px;height:360px;object-fit:contain}</style>"
            +"<script>window.loads=0;</script><button id='play' style='position:absolute;left:40px;top:20px;width:130px;height:50px' onclick='v.play()'>Play</button>"
            +"<button id='full' style='position:absolute;left:210px;top:20px;width:160px;height:50px' onclick='if(v.webkitEnterFullscreen)v.webkitEnterFullscreen();else if(v.requestFullscreen)v.requestFullscreen();else v.webkitRequestFullscreen()'>Fullscreen</button>"
            +"<video id='v' controls playsinline loop muted onloadstart='window.loads++' src='"+media(clip)+"'></video>");
        tapElement("play");waitFor("v.readyState>=2 && v.currentTime>.2 && !v.paused","true");
        inlinePicture("v","inline-"+clip,aspect);
        holdOk();waitFor("__tvPlayer.active()","true");
        check("true".equals(eval("(function(){var r=v.getBoundingClientRect();return r.left===0&&r.top===0&&Math.abs(r.width-innerWidth)<2&&Math.abs(r.height-innerHeight)<2})()")),"Shortcut fills viewport: "+clip);
        inlinePicture("v","focused-"+clip,aspect);
        check("true".equals(eval("loads===1 && !v.paused")),"Fullscreen does not restart playback: "+clip);
        key(KeyEvent.KEYCODE_MENU);
        check(((View)field("chrome")).getVisibility()==View.VISIBLE && !"true".equals(eval("v.paused")),"Menu overlays running player: "+clip);
        key(KeyEvent.KEYCODE_MENU);key(KeyEvent.KEYCODE_BACK);
        waitFor("!__tvPlayer.active() && !v.paused && v.getBoundingClientRect().width===640","true");
        check(true,"Back restores inline playback: "+clip);
        tapElement("full");waitNative(true);
        View host=(View)field("fullScreenHost"),root=(View)field("root");
        check(host.getWidth()==root.getWidth() && host.getHeight()==root.getHeight() && web.getVisibility()==View.VISIBLE && web.isHardwareAccelerated(),"Native fullscreen dimensions and live compositor: "+clip);
        picture("native-"+clip,0,0,root.getWidth(),root.getHeight(),aspect);
        key(KeyEvent.KEYCODE_MENU);
        check(((View)field("chrome")).getVisibility()==View.VISIBLE && field("fullScreen")!=null,"Menu available over native fullscreen: "+clip);
        key(KeyEvent.KEYCODE_MENU);key(KeyEvent.KEYCODE_BACK);waitNative(false);
        check(web.getWidth()==root.getWidth() && web.getHeight()==root.getHeight(),"Exit native fullscreen preserves page size: "+clip);
    }
    private void iframeVideo() throws Exception {
        String child="<style>html,body{margin:0;width:100%;height:100%;background:black}video{width:100%;height:100%;object-fit:contain}</style>"
            +"<video id='v' muted loop playsinline onclick='this.play()' src='"+media("corners-16x9.mp4")+"'></video>"
            +"<script>parent.postMessage('boot','*');setInterval(function(){parent.postMessage(v.currentTime,'*')},500)</script>";
        String escaped=child.replace("&","&amp;").replace("\"","&quot;").replace("<","&lt;");
        load("<!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'><title>Media Fixture</title>"
            +"<style>body{margin:0;background:#243648}iframe{position:absolute;left:40px;top:80px;width:640px;height:360px;border:0}</style>"
            +"<script>window.boots=0;window.videoTime=0;addEventListener('message',function(e){if(e.data==='boot')boots++;if(typeof e.data==='number')videoTime=e.data;});</script>"
            +"<iframe id='player' allowfullscreen sandbox='allow-scripts' srcdoc=\""+escaped+"\"></iframe>");
        waitFor("boots===1","true");tapElement("player");waitFor("videoTime>.2","true");
        check("true".equals(eval("player.contentDocument===null")),"Hoster frame has an opaque origin");
        inlinePicture("player","iframe-inline",16d/9);
        holdOk();waitFor("__tvPlayer.active()","true");
        check("true".equals(eval("Math.abs(player.getBoundingClientRect().width-innerWidth)<2 && Math.abs(player.getBoundingClientRect().height-innerHeight)<2")),"Hoster frame fills viewport");
        inlinePicture("player","iframe-focused",16d/9);
        check("true".equals(eval("boots===1 && videoTime>.2")),"Hoster stream survives fullscreen without iframe reload");
        key(KeyEvent.KEYCODE_BACK);waitFor("!__tvPlayer.active()","true");
        check("true".equals(eval("boots===1 && player.getBoundingClientRect().width===640")),"Hoster frame restored without reload");
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            getTargetContext().getSharedPreferences("tv", 0).edit()
                    .putBoolean("helpSeen", true).putBoolean("pointer", false)
                    .putString("home", UrlPolicy.HOME).commit();
            activity = (MainActivity) startActivitySync(new Intent(getTargetContext(), MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Field field = MainActivity.class.getDeclaredField("web"); field.setAccessible(true);
            web = (WebView) field.get(activity);
            waitForIdleSync();
            waitForActivityFocus();
            check(field("portalChooser") != null, "Launch shows the portal chooser");
            key(KeyEvent.KEYCODE_DPAD_CENTER);
            check(field("portalChooser") == null, "OK opens the focused portal");
            View root=(View)field("root");
            android.graphics.Point screen=new android.graphics.Point();
            runOnMainSync(()->activity.getWindowManager().getDefaultDisplay().getRealSize(screen));
            check(web.getWidth()==screen.x && web.getHeight()==screen.y && root.getWidth()==screen.x && root.getHeight()==screen.y,"Webpage uses entire physical screen");
            check(((View)field("chrome")).getVisibility()==View.GONE,"Menus initially hidden");
            key(KeyEvent.KEYCODE_MENU);
            check(((View)field("chrome")).getVisibility()==View.VISIBLE && ((View)field("toolbar")).getBackground() instanceof GradientDrawable,"Menu key shows rounded chrome");
            key(KeyEvent.KEYCODE_MENU);
            check(((View)field("chrome")).getVisibility()==View.GONE && web.getHeight()==root.getHeight(),"Closing menu never resizes webpage");
            // Exercise video rendering before the independent text-input regression checks.
            video("corners-16x9.mp4",16d/9);
            video("corners-4x3.mp4",4d/3);
            iframeVideo();
            runOnMainSync(() -> {
                web.stopLoading();
                web.loadDataWithBaseURL(UrlPolicy.HOME,
                    "<!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'>"
                    + "<title>TV Smoke</title><style>body{margin:0;background:#fff;height:1600px}"
                    + "button,input{position:absolute;width:120px;height:45px}"
                    + "#a{left:20px;top:20px}#b{left:180px;top:20px}#q{left:180px;top:100px}</style>"
                    + "<button id='a'>Home</button><button id='b' onclick='window.clicked=true'>Open</button>"
                    + "<input id='q' aria-label='Search'>", "text/html", "UTF-8", null);
                web.requestFocus();
            });
            waitFor("document.title === 'TV Smoke' && !!window.__tvNav", "true");
            key(KeyEvent.KEYCODE_DPAD_DOWN);
            check("\"a\"".equals(eval("(function(){var p=__tvNav.select();return document.elementFromPoint(p.x,p.y).id})()")), "Initial remote focus");
            key(KeyEvent.KEYCODE_DPAD_RIGHT);
            check("\"b\"".equals(eval("(function(){var p=__tvNav.select();return document.elementFromPoint(p.x,p.y).id})()")), "Remote right selects button");
            key(KeyEvent.KEYCODE_DPAD_CENTER);
            waitFor("window.clicked === true", "true"); check(true, "Native touch activates HTML button");
            key(KeyEvent.KEYCODE_DPAD_DOWN); key(KeyEvent.KEYCODE_DPAD_CENTER);
            waitFor("document.activeElement.id", "\"q\""); check(true, "Native touch activates text input");
            sendStringSync("t"); waitFor("document.getElementById('q').value", "\"t\"");
            sendStringSync("v"); waitFor("document.getElementById('q').value", "\"tv\"");
            check(true, "Text entry reaches WebView input");
            key(KeyEvent.KEYCODE_BACK); SystemClock.sleep(800);
            key(KeyEvent.KEYCODE_MENU);
            key(KeyEvent.KEYCODE_DPAD_RIGHT); key(KeyEvent.KEYCODE_DPAD_RIGHT); key(KeyEvent.KEYCODE_DPAD_CENTER);
            check(getTargetContext().getSharedPreferences("tv", 0).getBoolean("pointer", false), "Menu enables pointer mode");
            Field pointer = MainActivity.class.getDeclaredField("pointerX"); pointer.setAccessible(true);
            float before = pointer.getFloat(activity);
            key(KeyEvent.KEYCODE_DPAD_RIGHT);
            check(pointer.getFloat(activity) > before, "Pointer moves after keyboard dismiss");
            result.putString("suite_complete","tv-navigation-video-1.1");
            result.putInt("assertions",assertions);
            result.putString("stream", "PASS: " + assertions + " native assertions; navigation, menus, inline video, native fullscreen, shortcut, aspect ratios and hoster frame.\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable error) {
            String diagnostics="";
            if(web!=null)try {
                diagnostics=eval("JSON.stringify({viewport:[innerWidth,innerHeight],video:(function(){var v=document.querySelector('video');return v?{ready:v.readyState,network:v.networkState,time:v.currentTime,paused:v.paused,error:v.error&&v.error.code,rect:v.getBoundingClientRect().toJSON?v.getBoundingClientRect().toJSON():null}:null})(),title:document.title})");
                Bitmap shot=getUiAutomation().takeScreenshot();
                if(shot!=null)try(FileOutputStream out=getTargetContext().openFileOutput("failure.png",0)){shot.compress(Bitmap.CompressFormat.PNG,100,out);shot.recycle();}
            }catch(Exception ignored){}
            result.putString("stream", "FAIL: " + error + " after " + assertions + " assertions\n"+diagnostics+"\n");
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
