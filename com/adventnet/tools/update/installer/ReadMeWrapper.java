package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.Serializable;
import java.net.URL;
import java.util.Properties;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.event.HyperlinkEvent.EventType;

public class ReadMeWrapper extends JDialog implements HyperlinkListener, Runnable, ParameterChangeListener {
   private boolean initialized = false;
   private Applet applet = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   static BuilderResourceBundle resourceBundle = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel2 = null;
   JButton JButton1 = null;
   JPanel JPanel1 = null;
   private ParameterObject po = null;
   private String current_urlName = "";
   private String title = null;
   private ReadmeUI read = null;

   public ReadMeWrapper(String urlName) {
      this.init();
      this.setPage(urlName);
   }

   public ReadMeWrapper() {
      this.pack();
   }

   public ReadMeWrapper(Applet applet) {
      this.applet = applet;
      this.pack();
      this.setDefaultCloseOperation(2);
   }

   @Override
   public void setVisible(boolean bl) {
      if (bl) {
         this.init();
         this.start();
      } else {
         this.stop();
      }

      super.setVisible(bl);
   }

   public void init() {
      if (this.getParameter("RESOURCE_PROPERTIES") != null) {
         this.localePropertiesFileName = this.getParameter("RESOURCE_PROPERTIES");
      }

      resourceBundle = Utility.getBundle(this.localePropertiesFileName, this.getParameter("RESOURCE_LOCALE"), this.applet);
      if (!this.initialized) {
         this.setSize(this.getPreferredSize().width + 491, this.getPreferredSize().height + 384);
         this.setTitle(resourceBundle.getString("ReadMe"));
         Container container = this.getContentPane();
         container.setLayout(new BorderLayout());

         try {
            this.initVariables();
            this.setUpGUI(container);
            this.setUpProperties();
            this.setUpConnections();
         } catch (Exception var3) {
            this.showStatus(resourceBundle.getString("Error in init method"), var3);
         }

         this.initialized = true;
         if (this.title != null) {
            super.setTitle(this.title);
         }
      }
   }

   public String getParameter(String input) {
      if (this.po != null && this.po.getParameter(input) != null) {
         return (String)this.po.getParameter(input);
      } else {
         String value = null;
         if (this.applet != null) {
            value = this.applet.getParameter(input);
         } else {
            value = (String)Utility.getParameter(input);
         }

         if (value == null) {
            if (input.equals("RESOURCE_LOCALE")) {
               value = "en_US";
            }

            if (input.equals("RESOURCE_PROPERTIES")) {
               value = "UpdateManagerResources";
            }
         }

         return value;
      }
   }

   public void stop() {
      if (this.running) {
         this.running = false;
      }
   }

   public void start() {
      if (!this.running) {
         this.running = true;
      }
   }

   public void setProperties(Properties props) {
      if (this.po != null) {
         this.po.setParameters(props);
      }
   }

   public void setUpProperties() {
      this.setSize(new Dimension(500, 500));

      try {
         this.JButton1.setHorizontalTextPosition(4);
         this.JButton1.setText(resourceBundle.getString("Close"));
         this.JButton1.setMnemonic('C');
      } catch (Exception var2) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JButton1, var2);
      }

      this.JButton1.setFont(UpdateManagerUtil.getFont());
      this.JPanel1.setPreferredSize(new Dimension(this.JPanel1.getPreferredSize().width + 453, this.JPanel1.getPreferredSize().height + 287));
      this.JButton1.setPreferredSize(new Dimension(this.JButton1.getPreferredSize().width + 12, this.JButton1.getPreferredSize().height + 0));
      this.JPanel2.setPreferredSize(new Dimension(this.JPanel2.getPreferredSize().width + 368, this.JPanel2.getPreferredSize().height + 0));
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.JPanel2 = new JPanel();
      this.JButton1 = new JButton();
      this.JPanel1 = new JPanel();
      this.initializeParameters();
   }

   @Override
   public void setParameterObject(ParameterObject paramObj) {
      this.po = paramObj;
   }

   private void initializeParameters() {
      if (this.po != null) {
         this.po.addParameterChangeListener(this);
      }
   }

   @Override
   public void destroy() {
      if (this.po != null) {
         this.po.removeParameterChangeListener(this);
      }
   }

   @Override
   public void parameterChanged(ParameterObject paramObj) {
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new BorderLayout(5, 5));
      this.Top.add(this.JPanel2, "South");
      this.JPanel2.setLayout(new FlowLayout(1, 5, 5));
      this.JPanel2.add(this.JButton1);
      this.Top.add(this.JPanel1, "Center");
      this.JPanel1.setLayout(new BorderLayout(5, 5));
   }

   public void setUpConnections() {
      ReadMeWrapper.JButton1_JPanel2_conn JButton1_JPanel2_conn1 = new ReadMeWrapper.JButton1_JPanel2_conn();
      this.JButton1.addActionListener(JButton1_JPanel2_conn1);
   }

   public void showStatus(String message) {
      System.out.println("Internal Error :" + message);
   }

   public void showStatus(String message, Exception ex) {
      System.out.println("Internal Error :" + message);
      ex.printStackTrace();
   }

   public void addReadMePanel(JPanel panel) {
      if (panel != null) {
         this.JPanel1.add(panel);
         this.read = (ReadmeUI)panel;
         this.read.editor.addHyperlinkListener(this);
      }
   }

   public void addTabbedPane(JTabbedPane pane) {
      if (pane != null) {
         this.JPanel1.add(pane);
         this.read = (ReadmeUI)pane.getComponentAt(0);
         this.read.editor.addHyperlinkListener(this);
      }
   }

   public void addLogsPanel(JPanel panel) {
      if (panel != null) {
         this.JPanel1.add(panel);
      }
   }

   public ReadMeWrapper(JDialog owner) {
      super((Dialog)owner);
      this.pack();
   }

   public ReadMeWrapper(JFrame owner) {
      super((Frame)owner);
      this.pack();
   }

   public void setDialogTitle(String s) {
      this.title = s;
   }

   @Override
   public void run() {
      try {
         URL url = new URL("file", "localhost", this.current_urlName);
         this.read.editor.setPage(url);
         this.setVisible(true);
      } catch (Exception var2) {
         System.err.println("File not found");
      }
   }

   public void setPage(String urlName) {
      if (urlName.startsWith("patchtemp")) {
         if (urlName.startsWith("/")) {
            this.current_urlName = urlName.substring(1);
         } else {
            this.current_urlName = urlName;
         }
      } else {
         this.current_urlName = urlName;
      }

      SwingUtilities.invokeLater(this);
   }

   public void showCornered() {
      Point pt = new Point(30, 30);
      Toolkit toolkit = Toolkit.getDefaultToolkit();
      Dimension dim = toolkit.getScreenSize();
      int total = (int)dim.getWidth();
      int ori = pt.x + 500;
      if (ori > total) {
         int diff = ori - total;
         pt.x -= diff;
         this.setLocation(pt);
      } else {
         this.setLocation(pt);
      }

      this.setVisible(true);
   }

   @Override
   public void hyperlinkUpdate(HyperlinkEvent e) {
      if (e.getEventType() == EventType.ENTERED) {
         this.read.editor.setCursor(Cursor.getPredefinedCursor(12));
      } else if (e.getEventType() == EventType.EXITED) {
         this.read.editor.setCursor(Cursor.getPredefinedCursor(0));
      } else if (e.getEventType() == EventType.ACTIVATED) {
         CommonUtil.displayURL(e.getURL().toExternalForm());
      }
   }

   class JButton1_JPanel2_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         ReadMeWrapper.this.dispose();
      }
   }
}
