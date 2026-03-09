package com.adventnet.tools.prevalent;

import java.applet.Applet;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Image;
import java.io.File;
import java.io.Serializable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.Hashtable;
import javax.swing.ImageIcon;
import javax.swing.JPanel;

public class ImageComponent extends JPanel implements Serializable {
   protected String labelText = "Image";
   protected Applet app = null;
   protected String imageName = "images/bean.jpg";
   protected String imageName1 = "";
   protected String imageName2 = "";
   protected String imageName3 = "";
   protected String imageName4 = "";
   protected String imageName5 = "";
   protected String imageName6 = "";
   protected boolean image = true;
   protected Color bgColor = Color.lightGray;
   protected Color fgColor = Color.black;
   protected Font labelFont = new Font("Helvetica", 1, 12);
   protected String[] greenTriggers = new String[]{"On", "1", "Up"};
   protected String[] redTriggers = new String[]{"Off", "2", "Down", "Critical"};
   protected String[] yellowTriggers = new String[]{"Minor", "3", "6"};
   protected String[] cyanTriggers = new String[]{"Warning", "4"};
   protected String[] orangeTriggers = new String[]{"Major", "5"};
   protected String[] grayTriggers = new String[]{"Unknown", "0", "Default"};
   protected String flag = "green";
   protected Hashtable imagesHTable = null;
   protected int wid = 0;
   protected int hgt = 0;
   protected transient Image buffer = null;
   protected transient Image img = null;
   protected transient Image img1 = null;
   protected transient Image img2 = null;
   protected transient Image img3 = null;
   protected transient Image img4 = null;
   protected transient Image img5 = null;
   protected transient Image img6 = null;
   protected transient Image tempimg = null;
   protected transient Graphics gbuffer = null;
   private transient ImageIcon imageIcon;
   protected String previousImage = "";

   public ImageComponent() {
      this.imagesHTable = new Hashtable(13);
   }

   public ImageComponent(Applet app) {
      this();
      this.app = app;
   }

   @Override
   public Dimension getPreferredSize() {
      return super.getPreferredSize();
   }

   public void setImageResult(long diff) {
      if (this.image) {
         this.imageName = String.valueOf(diff);
         this.imageName = "images/" + this.imageName + ".jpg";
         if (!this.previousImage.equals(this.imageName)) {
            this.setValues();
            this.repaint();
            this.previousImage = this.imageName;
         }
      } else {
         this.labelText = String.valueOf(diff);
         this.repaint();
      }
   }

   public void setImageResult(String diff) {
      if (this.image) {
         this.imageName = diff;
         this.imageName = "images/" + this.imageName + ".jpg";
         if (!this.previousImage.equals(this.imageName)) {
            this.setValues();
            this.repaint();
            this.previousImage = this.imageName;
         }
      } else {
         this.labelText = diff;
         this.repaint();
      }
   }

   public void setIconResult(long diff) {
      Color newbgColor = this.getColorValue(String.valueOf(diff));
      if (newbgColor != this.bgColor) {
         this.bgColor = newbgColor;
         this.setBackground(this.bgColor);
         this.repaint();
      }
   }

   public void setIconResult(String diff) {
      Color newbgColor = this.getColorValue(diff);
      if (newbgColor != this.bgColor) {
         this.bgColor = newbgColor;
         this.setBackground(this.bgColor);
         this.repaint();
      }
   }

   public void setValues() {
      this.setValues(this.imageName);
   }

   private void setValues(String imageName) {
      this.img = this.addImage(imageName);
      this.setValues(this.img);
   }

   private void setValues(Image img) {
      this.img = img;
      if (img != null) {
         this.setPreferredSize(new Dimension(img.getWidth(null), img.getHeight(null)));
         this.revalidate();
         if (this.buffer != null) {
            this.gbuffer = this.buffer.getGraphics();
            if (this.gbuffer != null) {
               this.gbuffer.setColor(this.bgColor);
               this.gbuffer.fillRect(0, 0, this.wid, this.hgt);
               this.gbuffer.drawImage(img, 0, 0, this.wid - 1, this.hgt - 1, this);
            }
         }
      }
   }

   public Image addImage(String name) {
      name = name.trim();
      this.tempimg = (Image)this.imagesHTable.get(name);
      if (this.tempimg != null) {
         return this.tempimg;
      } else {
         ImageIcon ic = this.findImage(name);
         if (ic != null) {
            this.tempimg = ic.getImage();
            this.imagesHTable.put(name, this.tempimg);
            return this.tempimg;
         } else {
            return null;
         }
      }
   }

   private ImageIcon findImage(String name) {
      String imageFile = name;
      ImageIcon imgIcon = null;
      if (name.equals("")) {
         return null;
      } else {
         try {
            String replacer = name.replace('\\', '/');
            name = replacer;
            String str = imageFile;
            if (imageFile.indexOf(47) > -1 && !imageFile.startsWith("/")) {
               str = '/' + imageFile;
            }

            URL url = null;

            try {
               url = this.getClass().getResource(str);
            } catch (Exception var15) {
               System.out.println("Exception getting Image from : " + str);
            }

            if (url != null) {
               imgIcon = this.getTheImage(url);
            }
         } catch (Exception var16) {
            System.out.println("Exception getting image from the Component Jar");
         }

         if (imgIcon == null && this.app == null) {
            try {
               File f = new File(name);
               if (f.exists()) {
                  String path = f.getAbsolutePath();
                  path = path.replace('\\', '/');
                  URL url = new URL("file", "", "//" + path);
                  if (url != null) {
                     imgIcon = this.getTheImage(url);
                  }
               }
            } catch (Exception var14) {
               System.out.println("Exception getting Image from Absoulte Path");
            }
         }

         if (imgIcon == null && this.app != null) {
            URL docBaseUrl = this.app.getDocumentBase();
            int port = docBaseUrl.getPort();
            String host = docBaseUrl.getHost();

            try {
               URL url;
               if (port != -1) {
                  url = this.app.getClass().getResource("/http://" + host + ":" + port + "/" + imageFile);
               } else {
                  url = this.app.getClass().getResource("/http://" + host + "/" + imageFile);
               }

               imgIcon = this.getTheImage(url);
            } catch (Exception var13) {
               System.out.println("Exception getting image from WebServer Base!");
            }

            if (imgIcon == null) {
               try {
                  URL docBase = this.app.getDocumentBase();
                  String documentBase = docBase.toString();
                  documentBase = documentBase.replace('\\', '/');
                  int index1 = documentBase.lastIndexOf("/");
                  if (index1 != -1) {
                     documentBase = documentBase.substring(0, index1 + 1);
                  }

                  URL url = new URL(documentBase + "/" + imageFile);
                  imgIcon = this.getTheImage(url);
               } catch (Exception var12) {
                  System.out.println("Exception getting image from Document Base");
               }
            }

            if (imgIcon == null) {
               try {
                  URL codeBase = this.app.getCodeBase();
                  String codeBaseString = codeBase.toString();
                  codeBaseString = codeBaseString.replace('\\', '/');
                  int index1 = codeBaseString.lastIndexOf("/");
                  if (index1 != -1) {
                     codeBaseString = codeBaseString.substring(0, index1 + 1);
                  }

                  URL url = new URL(codeBaseString + "/" + imageFile);
                  imgIcon = this.getTheImage(url);
               } catch (Exception var11) {
                  System.out.println("Exception getting image from CodeBase");
               }
            }
         }

         return imgIcon;
      }
   }

   private ImageIcon getTheImage(URL urlArg) {
      if (urlArg == null) {
         return null;
      } else {
         ImageIcon icon = null;
         if (urlArg != null && urlArg.toString().endsWith(".png")) {
            try {
               Class cls = Class.forName("com.sun.jimi.core.component.JimiCanvas");
               Constructor cons = cls.getConstructor(URL.class);
               Method meth = cls.getMethod("getImage", null);
               Object obj = cons.newInstance(urlArg);
               Image image = (Image)meth.invoke(obj, null);
               icon = new ImageIcon(image);
            } catch (Throwable var8) {
               if (var8 instanceof ClassNotFoundException || var8 instanceof NoClassDefFoundError) {
                  System.err.println("ERROR : " + var8.getClass().getName() + " occured. JimiProClasses.zip might not have been added to the classpath.");
               }

               var8.printStackTrace();
            }
         } else {
            icon = new ImageIcon(urlArg);
         }

         return icon != null && icon.getIconHeight() != -1 && icon.getIconWidth() != -1 ? icon : null;
      }
   }

   public Color getColorValue(String val) {
      if (val == null) {
         return this.bgColor;
      } else if (this.isTheColor(this.greenTriggers, Color.green, val)) {
         this.flag = "green";
         return Color.green;
      } else if (this.isTheColor(this.redTriggers, Color.red, val)) {
         this.flag = "red";
         return Color.red;
      } else if (this.isTheColor(this.yellowTriggers, Color.yellow, val)) {
         this.flag = "yellow";
         return Color.yellow;
      } else if (this.isTheColor(this.orangeTriggers, Color.orange, val)) {
         this.flag = "orange";
         return Color.orange;
      } else if (this.isTheColor(this.cyanTriggers, Color.cyan, val)) {
         this.flag = "cyan";
         return Color.cyan;
      } else if (this.isTheColor(this.grayTriggers, Color.gray, val)) {
         this.flag = "gray";
         return Color.gray;
      } else {
         return this.bgColor;
      }
   }

   public boolean isTheColor(String[] s, Color c, String val) {
      if (s != null) {
         for (int i = 0; i < s.length; i++) {
            if (val.equals(s[i])) {
               return true;
            }

            if (s[i] != null && s[i].equals("default")) {
               this.bgColor = c;
            }
         }
      }

      return false;
   }

   public String getLabelText() {
      return this.labelText;
   }

   public void setLabelText(String s) {
      this.labelText = s;
      this.repaint();
   }

   public String getImageName() {
      return this.imageName;
   }

   public void setImageName(String s) {
      this.imageName = s;
      this.setValues();
      this.repaint();
   }

   public void setImageIcon(ImageIcon icon) {
      this.imageIcon = icon;
      this.setValues(icon.getImage());
      this.repaint();
   }

   public ImageIcon getImageIcon() {
      return this.imageIcon;
   }

   public String getImageName1() {
      return this.imageName1;
   }

   public void setImageName1(String s) {
      this.imageName1 = s;
      this.setValues();
      this.repaint();
   }

   public String getImageName2() {
      return this.imageName2;
   }

   public void setImageName2(String s) {
      this.imageName2 = s;
      this.setValues();
      this.repaint();
   }

   public String getImageName3() {
      return this.imageName3;
   }

   public void setImageName3(String s) {
      this.imageName3 = s;
      this.setValues();
      this.repaint();
   }

   public String getImageName4() {
      return this.imageName4;
   }

   public void setImageName4(String s) {
      this.imageName4 = s;
      this.setValues();
      this.repaint();
   }

   public String getImageName5() {
      return this.imageName5;
   }

   public void setImageName5(String s) {
      this.imageName5 = s;
      this.setValues();
      this.repaint();
   }

   public String getImageName6() {
      return this.imageName6;
   }

   public void setImageName6(String s) {
      this.imageName6 = s;
      this.setValues();
      this.repaint();
   }

   public boolean isImage() {
      return this.image;
   }

   public void setImage(boolean b) {
      this.image = b;
      this.repaint();
   }

   public Color getBgColor() {
      return this.bgColor;
   }

   public void setBgColor(Color c) {
      this.bgColor = c;
      this.repaint();
   }

   public Color getFgColor() {
      return this.fgColor;
   }

   public void setFgColor(Color c) {
      this.fgColor = c;
      this.repaint();
   }

   public Font getLabelFont() {
      return this.labelFont;
   }

   public void setLabelFont(Font f) {
      this.labelFont = f;
      this.repaint();
   }

   public String[] getGreenTriggers() {
      return this.greenTriggers;
   }

   public void setGreenTriggers(String[] s) {
      this.greenTriggers = s;
   }

   public String[] getRedTriggers() {
      return this.redTriggers;
   }

   public void setRedTriggers(String[] s) {
      this.redTriggers = s;
   }

   public String[] getYellowTriggers() {
      return this.yellowTriggers;
   }

   public void setYellowTriggers(String[] s) {
      this.yellowTriggers = s;
   }

   public String[] getCyanTriggers() {
      return this.cyanTriggers;
   }

   public void setCyanTriggers(String[] s) {
      this.cyanTriggers = s;
   }

   public String[] getOrangeTriggers() {
      return this.orangeTriggers;
   }

   public void setOrangeTriggers(String[] s) {
      this.orangeTriggers = s;
   }

   public String[] getGrayTriggers() {
      return this.grayTriggers;
   }

   public void setGrayTriggers(String[] s) {
      this.grayTriggers = s;
   }
}
