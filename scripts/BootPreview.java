// SPDX-License-Identifier: Apache-2.0
// Disposable API 35 emulator fixture, never included in Android products.
package org.reignos.bootpreview;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.WindowInsets;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipFile;

public final class BootPreview extends Activity {
    final Bitmap[] images = new Bitmap[144];
    final int[] x = new int[144], y = new int[144];
    static String text(ZipFile zip, String name) throws IOException {
        try (InputStream in=zip.getInputStream(zip.getEntry(name))) {
            return new String(in.readAllBytes(), StandardCharsets.US_ASCII);
        }
    }
    void load() throws IOException {
        File file=new File(getCacheDir(), "bootanimation.zip");
        try (InputStream input=getAssets().open(file.getName());
             OutputStream output=new FileOutputStream(file)) {
            input.transferTo(output);
        }
        try (ZipFile zip=new ZipFile(file)) {
            if (!text(zip,"desc.txt").equals("432 352 30\np 1 0 part0\np 0 0 part1\n"))
                throw new IOException("Unexpected animation");
            int i=0;
            for (String part : new String[]{"part0/", "part1/"}) {
                for (String line : text(zip,part+"trim.txt").split("\n")) {
                    String[] bounds=line.split("[x+]");
                    x[i]=Integer.parseInt(bounds[2]);
                    y[i]=Integer.parseInt(bounds[3]);
                    String path=String.format(Locale.ROOT,"%s%04d.png",part,i);
                    try (InputStream stream=zip.getInputStream(zip.getEntry(path))) {
                        Bitmap frame=BitmapFactory.decodeStream(stream);
                        if (frame==null || frame.getWidth()!=Integer.parseInt(bounds[0])
                                || frame.getHeight()!=Integer.parseInt(bounds[1]))
                            throw new IOException("Bad PNG " + path);
                        frame.setDensity(Bitmap.DENSITY_NONE);
                        images[i++]=frame;
                    }
                }
            }
            if (i!=images.length) throw new IOException("Missing frames");
        }
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().getDecorView().post(() -> {
            if (getWindow().getInsetsController()!=null)
                getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        });
        new Thread(() -> {
            try { load(); }
            catch (IOException ex) { throw new IllegalStateException(ex); }
            runOnUiThread(() -> setContentView(new View(this) {
                private long start=-1;
                private boolean done;
                @Override protected void onDraw(Canvas canvas) {
                    long now=SystemClock.uptimeMillis();
                    if (start<0) start=now;
                    int tick=(int)Math.min(198,(now-start)*30/1000);
                    int i=tick<90 ? tick : 90+(tick-90)%54;
                    canvas.drawColor(0xff000000);
                    canvas.drawBitmap(images[i],(getWidth()-432)/2+x[i],(getHeight()-352)/2+y[i],null);
                    if (tick<198) postInvalidateOnAnimation();
                    else if (!done) {
                        done=true;
                        Log.i("ReignPreview","decoded=144 final=90");
                    }
                }
            }));
        }).start();
    }
}
