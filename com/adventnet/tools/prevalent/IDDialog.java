package com.adventnet.tools.prevalent;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.io.IOException;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JWindow;
import javax.swing.KeyStroke;

public class IDDialog extends JWindow implements MouseListener, WindowListener, ActionListener {
   private JTextArea msgArea = new JTextArea();
   private String clickMsg = "Click here to view complete docs";
   private JLabel clickLabel = new JLabel(this.clickMsg);
   private String docURL = null;
   private Window owner;
   private ActionListener actLis;

   public IDDialog(JFrame ownerArg) {
      super((Frame)ownerArg);
      this.owner = ownerArg;
      this.init();
   }

   public void setActionListener(ActionListener actLisArg) {
      this.actLis = actLisArg;
   }

   private void init() {
      this.getContentPane().setBackground(new Color(255, 255, 237));
      ((JComponent)this.getContentPane()).setBorder(BorderFactory.createLineBorder(Color.black, 1));
      this.msgArea.setOpaque(false);
      this.msgArea.setEditable(false);
      this.msgArea.setLineWrap(true);
      this.msgArea.setWrapStyleWord(true);
      this.msgArea.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
      this.getContentPane().add(this.msgArea);
      this.getContentPane().add(this.clickLabel, "South");
      this.addMouseListener(this);
      this.msgArea.addMouseListener(this);
      this.clickLabel.addMouseListener(this);
      this.clickLabel.setCursor(Cursor.getPredefinedCursor(12));
      this.clickLabel.setBackground(this.msgArea.getBackground());
      this.clickLabel.setForeground(Color.blue);
      this.addWindowListener(this);
      KeyStroke escStroke = KeyStroke.getKeyStroke(27, 0);
      this.getRootPane().registerKeyboardAction(this, " ", escStroke, 2);
      this.setSize(450, 150);
   }

   public void showHelpMessage(String hlpMsgArg, String docURLArg, Point point) {
      this.msgArea.setText(hlpMsgArg);
      this.docURL = docURLArg;
      this.clickLabel.setText(this.docURL);
      this.clickLabel.setVisible(this.docURL != null);
      this.showCentered(point);
   }

   private void showCentered(Point point) {
      Toolkit toolkit = Toolkit.getDefaultToolkit();
      Dimension dim = toolkit.getScreenSize();
      int total = (int)dim.getWidth();
      int ori = point.x + 450;
      if (ori > total) {
         int diff = ori - total;
         point.x -= diff;
         this.setLocation(point);
      } else {
         this.setLocation(point);
      }

      this.setVisible(true);
   }

   @Override
   public void mousePressed(MouseEvent evt) {
      Object obj = evt.getSource();
      if (obj == this.clickLabel) {
         this.displayURL(this.docURL);
      } else {
         this.disappear();
      }
   }

   public void disappear() {
      this.setVisible(false);
      if (this.actLis != null) {
         this.actLis.actionPerformed(new ActionEvent(this, 0, "DISAPPEARED"));
      }
   }

   @Override
   public void actionPerformed(ActionEvent aEvtArg) {
      this.disappear();
   }

   @Override
   public void windowClosing(WindowEvent e) {
      this.disappear();
      this.dispose();
   }

   @Override
   public void windowDeactivated(WindowEvent e) {
      this.disappear();
   }

   @Override
   public void windowOpened(WindowEvent e) {
   }

   @Override
   public void windowClosed(WindowEvent e) {
   }

   @Override
   public void windowIconified(WindowEvent e) {
   }

   @Override
   public void windowDeiconified(WindowEvent e) {
   }

   @Override
   public void windowActivated(WindowEvent e) {
   }

   @Override
   public void mouseExited(MouseEvent evt) {
   }

   @Override
   public void mouseReleased(MouseEvent evt) {
   }

   @Override
   public void mouseClicked(MouseEvent evt) {
   }

   @Override
   public void mouseEntered(MouseEvent evt) {
   }

   private void displayURL(String url) {
      String WIN_ID = "Windows";
      String WIN_PATH = "rundll32";
      String WIN_FLAG = "url.dll,FileProtocolHandler";
      String UNIX_PATH = "netscape";
      String UNIX_FLAG = "-remote openURL";
      boolean windows = this.isWindowsPlatform();
      String cmd = null;

      try {
         if (windows) {
            if (url.startsWith("file")) {
               url = url.replace('/', '\\');
               String curl = "file://" + url.substring(7);
               url = curl;
            }

            cmd = WIN_PATH + " " + WIN_FLAG + " " + url;
            Process p = Runtime.getRuntime().exec(cmd);
         } else {
            if (!url.startsWith("http") && !url.startsWith("mailto")) {
               cmd = UNIX_PATH + " " + UNIX_FLAG + "(" + "file://" + System.getProperty("user.dir") + "/" + url + ")";
            } else {
               cmd = UNIX_PATH + " " + UNIX_FLAG + "(" + url + ")";
            }

            Process p = Runtime.getRuntime().exec(cmd);

            try {
               int exitCode = p.waitFor();
               if (exitCode != 0) {
                  cmd = UNIX_PATH + " " + url;
                  p = Runtime.getRuntime().exec(cmd);
                  Thread th = new Thread(new IDDialog.BrowserInvoker(p, url));
                  th.setPriority(3);
                  th.start();
               }
            } catch (InterruptedException var12) {
               System.err.println("Error bringing up browser, cmd='" + cmd + "'");
               System.err.println("Caught: " + var12);
            }
         }
      } catch (IOException var13) {
         System.err.println("Could not invoke browser, command=" + cmd);
         System.err.println("Caught: " + var13);
         Thread th = new Thread(new IDDialog.BrowserInvoker(null, url));
         th.setPriority(3);
         th.start();
      }
   }

   public boolean isWindowsPlatform() {
      String os = System.getProperty("os.name");
      return os != null && os.startsWith("Windows");
   }

   class BrowserInvoker implements Runnable {
      Process p;
      String url;

      public BrowserInvoker(Process pArg, String urlArg) {
         this.p = pArg;
         this.url = urlArg;
      }

      @Override
      public void run() {
         int exitCode = -1;
         if (this.p != null) {
            try {
               exitCode = this.p.waitFor();
            } catch (Exception var3) {
               System.err.println(var3);
            }
         }
      }
   }
}
