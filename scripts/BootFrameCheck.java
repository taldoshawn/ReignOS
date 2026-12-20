// SPDX-License-Identifier: Apache-2.0
// Inspect the API 35 test artifact on a desktop JDK. No Android SDK required.
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

public final class BootFrameCheck {
    static BufferedImage png(InputStream input) throws IOException {
        try (InputStream in=input) {
            BufferedImage image=ImageIO.read(in);
            if (image==null) throw new IOException("Unreadable PNG");
            return image;
        }
    }
    public static void main(String[] args) throws IOException {
        if (args.length!=2) throw new IllegalArgumentException(
            "Usage: java scripts/BootFrameCheck.java bootanimation.zip BootPreview.png");
        ImageIO.setUseCache(false);
        try (ZipFile archive=new ZipFile(args[0])) {
            try (InputStream desc=archive.getInputStream(archive.getEntry("desc.txt"))) {
                String data=new String(desc.readAllBytes(), StandardCharsets.US_ASCII);
                if (!data.equals("432 352 30\np 1 0 part0\np 0 0 part1\n"))
                    throw new IOException("Unexpected format");
            }
            int[] box;
            try (BufferedReader reader=new BufferedReader(new InputStreamReader(
                    archive.getInputStream(archive.getEntry("part1/trim.txt")),StandardCharsets.US_ASCII))) {
                String line=reader.readLine();
                if (line==null || !line.matches("[0-9]{1,3}x[0-9]{1,3}[+][0-9]{1,3}[+][0-9]{1,3}"))
                    throw new IOException("Missing trim rectangle");
                box=Arrays.stream(line.split("[x+]")).mapToInt(Integer::parseInt).toArray();
            }
            BufferedImage frame=png(archive.getInputStream(archive.getEntry("part1/0090.png")));
            BufferedImage screen=png(new FileInputStream(args[1]));
            if (screen.getWidth()<432 || screen.getHeight()<352 ||
                frame.getWidth()!=box[0] || frame.getHeight()!=box[1] ||
                box[2]+box[0]>432 || box[3]+box[1]>352) throw new IOException("Invalid geometry");
            int left=(screen.getWidth()-432)/2, top=(screen.getHeight()-352)/2;
            int different=0, lit=0;
            for (int y=0;y<352;y++) for (int x=0;x<432;x++) {
                int u=x-box[2], v=y-box[3];
                int rgb=(u>=0 && u<box[0] && v>=0 && v<box[1]) ? frame.getRGB(u,v)&0xffffff : 0;
                if (rgb!=0) lit++;
                if (rgb!=(screen.getRGB(x+left,y+top)&0xffffff)) different++;
            }
            System.out.printf("frame=90 pixels=%d lit=%d different=%d%n",432*352,lit,different);
            if (lit==0 || different!=0) throw new IOException("Empty or mismatched preview");
        }
    }
}
