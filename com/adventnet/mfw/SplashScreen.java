package com.adventnet.mfw;

import com.zoho.conf.Configuration;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JWindow;
import javax.swing.plaf.basic.BasicProgressBarUI;

public class SplashScreen extends JWindow {
   protected JProgressBar jp;
   protected SplashScreen.StartupPanel jpa;
   protected JFrame parentFrame;
   protected boolean showProgess = false;

   public SplashScreen(JFrame parent, String ImageLocArg) {
      this(parent, ImageLocArg, false);
   }

   public SplashScreen(JFrame parent, String ImageLocArg, boolean showprogbar) {
      super((Frame)parent);
      this.parentFrame = parent;
      this.showProgess = showprogbar;
      if (this.showProgess) {
         this.jp = new JProgressBar();
         this.jp.setOrientation(0);
         Font font = new Font(Configuration.getString("splashscreen.font.name", "arial"), 1, Configuration.getInteger("splashscreen.font.size", 10));
         this.jp.setFont(font);
         this.jp.setStringPainted(true);
         this.jp.setForeground(new Color(Configuration.getInteger("splashscreen.progress.color", 173)));
         BasicProgressBarUI ui = new BasicProgressBarUI() {
            @Override
            protected Color getSelectionBackground() {
               return new Color(Configuration.getInteger("splashscreen.fontforeground.color", 7894));
            }

            @Override
            protected Color getSelectionForeground() {
               return new Color(Configuration.getInteger("splashscreen.fontbackground.color", 255255));
            }
         };
         this.jp.setUI(ui);
      }

      this.jpa = new SplashScreen.StartupPanel(ImageLocArg, this.showProgess);
      this.getContentPane().setLayout(new BorderLayout(0, 0));
      if (this.showProgess) {
         this.setBounds(100, 103, this.jpa.getWidth(), this.jpa.getHeight() + this.jp.getHeight());
         this.getContentPane().add(this.jp, "South");
      } else {
         this.setBounds(100, 103, this.jpa.getWidth(), this.jpa.getHeight());
      }

      this.getContentPane().add(this.jpa, "Center");
      this.addWindowListener(new WindowAdapter() {});
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      this.setLocation(screenSize.width / 2 - this.getBounds().width / 2, screenSize.height / 2 - this.getBounds().height / 2);
   }

   public void showString(String showStrArg) {
      if (this.showProgess) {
         this.jp.setString(showStrArg);
      }
   }

   public void showProgress(int progress) {
      if (this.showProgess) {
         this.jp.setValue(progress);
      }
   }

   static ImageIcon createImageIcon(String imageName) {
      return new ImageIcon(imageName);
   }

   class StartupPanel extends JPanel {
      protected static final int BUFHEIGHT = 40;
      protected ImageIcon aboutIcon = null;
      protected int iHeight;
      protected int iWidth;
      protected String showstr;

      public StartupPanel(String ImageLocArg, boolean bool) {
         try {
            this.showstr = "";
            this.aboutIcon = SplashScreen.createImageIcon(ImageLocArg);
            this.iHeight = this.aboutIcon.getIconHeight();
            this.iWidth = this.aboutIcon.getIconWidth();
            this.setSize(this.iWidth, this.iHeight);
         } catch (Exception var5) {
            var5.printStackTrace();
         }
      }

      @Override
      public void paintComponent(Graphics g) {
         super.paintComponent(g);
         if (this.aboutIcon.getImage() != null) {
            g.drawImage(this.aboutIcon.getImage(), 0, 0, this.iWidth, this.iHeight, this);
         }

         g.drawString(this.showstr, 0, this.iHeight - 20);
      }
   }
}
