import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Rebuild the open-license coastal UI font atlases with Java's desktop font renderer. */
public final class CoastalFontAtlas {
    private static void atlas(String name,String file,int size,int style) throws Exception {
        Font font=Font.createFont(Font.TRUETYPE_FONT,Path.of(file).toFile()).deriveFont(style,(float)size);
        BufferedImage image=new BufferedImage(2048,1024,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(font);g.setColor(Color.WHITE);FontMetrics m=g.getFontMetrics();int x=3,y=3,height=m.getHeight();
        StringBuilder text=new StringBuilder("info face=\""+name+"\" size="+size+" bold=0 italic=0 charset=\"\" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=1,1\ncommon lineHeight="+height+" base="+m.getAscent()+" scaleW=2048 scaleH=1024 pages=1\npage id=0 file=\""+name+".png\"\nchars count=95\n");
        for(int c=32;c<127;c++) {
            var glyph=font.createGlyphVector(g.getFontRenderContext(),Character.toString((char)c));
            var bounds=glyph.getPixelBounds(g.getFontRenderContext(),0,0);
            int width=Math.max(1,bounds.width),h=Math.max(1,bounds.height);
            if(x+width>=2048){x=3;y+=height+3;}
            g.drawString(Character.toString((char)c),x-bounds.x,y-bounds.y);
            text.append("char id="+c+" x="+x+" y="+y+" width="+width+" height="+h+" xoffset="+bounds.x+" yoffset="+(m.getAscent()+bounds.y)+" xadvance="+m.charWidth(c)+" page=0 chnl=15\n");x+=width+3;
        }
        g.dispose();Path root=Path.of("src/main/resources/assets/coastal");Files.createDirectories(root);
        ImageIO.write(image,"png",root.resolve(name+".png").toFile());Files.writeString(root.resolve(name+".fnt"),text);
    }
    public static void main(String[] args) throws Exception {
        String serif="tools/fonts/lora/Lora[wght].ttf",hand="tools/fonts/caveat/Caveat[wght].ttf";
        atlas("serif",serif,40,Font.PLAIN);atlas("serif-bold",serif,40,Font.BOLD);
        atlas("heading",serif,80,Font.PLAIN);atlas("notes",hand,80,Font.PLAIN);
        Path root=Path.of("src/main/resources/assets/coastal");
        Files.copy(Path.of("tools/fonts/lora/OFL.txt"),root.resolve("Lora-OFL.txt"),StandardCopyOption.REPLACE_EXISTING);
        Files.copy(Path.of("tools/fonts/caveat/OFL.txt"),root.resolve("Caveat-OFL.txt"),StandardCopyOption.REPLACE_EXISTING);
    }
}
