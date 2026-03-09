package com.adventnet.tools.update.installer;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Frame;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.net.URL;
import java.util.ResourceBundle;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JWindow;
import javax.swing.KeyStroke;

public final class ContextSensitiveHelpWindow extends JWindow implements MouseListener, WindowListener, ActionListener, Runnable {
   private JTextArea msgArea = new JTextArea();
   String clickMsg = "Click here to view complete docs";
   private JLabel clickLabel = new JLabel(this.clickMsg);
   URL docURL = null;
   Thread runTh;
   Window owner;
   private ActionListener actLis;
   private ResourceBundle myBundle = null;

   public ContextSensitiveHelpWindow(JFrame ownerArg) {
      this(ownerArg, null);
   }

   public ContextSensitiveHelpWindow(JFrame ownerArg, ResourceBundle bundle) {
      super((Frame)ownerArg);
      this.owner = ownerArg;
      this.init();
   }

   public ContextSensitiveHelpWindow(JDialog ownerArg) {
      this(ownerArg, null);
   }

   public ContextSensitiveHelpWindow(JDialog ownerArg, ResourceBundle bundle) {
      super(ownerArg);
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

   public void showHelpMessage(String hlpMsgArg, URL docURLArg) {
      this.msgArea.setText(hlpMsgArg);
      this.docURL = docURLArg;
      this.clickLabel.setText(this.getString("Click here to view the complete docs"));
      this.clickLabel.setVisible(this.docURL != null);
      this.showCentered();
   }

   private void showCentered() {
      Rectangle rect = this.owner.getBounds();
      Point pt = new Point((this.owner.getWidth() - this.getWidth()) / 2, (this.owner.getHeight() - this.getHeight()) / 2);
      pt.x = pt.x + rect.x;
      pt.y = pt.y + rect.y;
      this.setLocation(pt);
      this.setVisible(true);
   }

   @Override
   public void mousePressed(MouseEvent evt) {
      Object obj = evt.getSource();
      if (obj == this.clickLabel) {
         this.runTh = new Thread(this);
         this.clickLabel.setText("Please wait...loading");
         this.runTh.start();
      } else {
         this.disappear(true);
      }
   }

   @Override
   public void run() {
      if (!BrowserControl.displayURL(this.docURL.toString())) {
         this.clickLabel.setText("Unable open " + this.docURL.toString());
      } else {
         this.clickLabel.setText("Finished");
         this.disappear(true);
         this.dispose();
      }
   }

   public static void main(String[] args) throws Exception {
      JFrame jf = new JFrame();
      jf.setSize(200, 200);
      jf.setVisible(true);
      new ContextSensitiveHelpWindow(jf);
   }

   public void disappear(boolean killThreadArg) {
      this.setVisible(false);
      if (killThreadArg && this.runTh != null && this.runTh.isAlive()) {
         this.runTh.stop();
         this.runTh = null;
      }

      if (this.actLis != null) {
         this.actLis.actionPerformed(new ActionEvent(this, 0, "DISAPPEARED"));
      }
   }

   @Override
   public void actionPerformed(ActionEvent aEvtArg) {
      this.disappear(true);
   }

   @Override
   public void windowClosing(WindowEvent e) {
      this.disappear(true);
      this.dispose();
   }

   @Override
   public void windowDeactivated(WindowEvent e) {
      this.disappear(true);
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

   private String getString(String key) {
      String ret = null;
      if (this.myBundle != null) {
         try {
            ret = this.myBundle.getString(key);
         } catch (Exception var4) {
         }
      }

      return ret != null && !ret.equals("") ? ret : key.trim();
   }
}
