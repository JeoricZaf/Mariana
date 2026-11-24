import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
public class HandFontAtlas {
 public static void main(String[] args) throws Exception {
  Font font=Font.createFont(Font.TRUETYPE_FONT,Path.of("tools/fonts/kalam/Kalam-Regular.ttf").toFile()).deriveFont(80f);
  BufferedImage img=new BufferedImage(2048,1024,BufferedImage.TYPE_INT_ARGB);
  Graphics2D g=img.createGraphics();g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setFont(font);g.setColor(Color.WHITE);
  FontMetrics m=g.getFontMetrics();int x=3,y=3,h=m.getHeight();
  StringBuilder s=new StringBuilder("info face=\"Kalam\" size=80 bold=0 italic=0 charset=\"\" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=1,1\ncommon lineHeight="+h+" base="+m.getAscent()+" scaleW=2048 scaleH=1024 pages=1\npage id=0 file=\"hand.png\"\nchars count=95\n");
  for(int c=32;c<127;c++) {
   var glyph=font.createGlyphVector(g.getFontRenderContext(),Character.toString((char)c));
   var bounds=glyph.getPixelBounds(g.getFontRenderContext(),0,0);
   int w=Math.max(1,bounds.width),gh=Math.max(1,bounds.height);
   if(x+w>=2048){x=3;y+=h+3;}
   g.drawString(Character.toString((char)c),x-bounds.x,y-bounds.y);
   s.append("char id="+c+" x="+x+" y="+y+" width="+w+" height="+gh+" xoffset="+bounds.x+" yoffset="+(m.getAscent()+bounds.y)+" xadvance="+m.charWidth(c)+" page=0 chnl=15\n");x+=w+3;
  }
  g.dispose();ImageIO.write(img,"png",Path.of("src/main/resources/assets/hand.png").toFile());Files.writeString(Path.of("src/main/resources/assets/hand.fnt"),s);
 }
}
