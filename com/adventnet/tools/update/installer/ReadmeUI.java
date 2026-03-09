package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateManagerUtil;
import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Properties;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.border.BevelBorder;

public class ReadmeUI extends JPanel implements ParameterChangeListener {
   private boolean initialized = false;
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel Readme = null;
   JLabel JLabel9 = null;
   JLabel readmeLabel = null;
   JSeparator JSeparator3 = null;
   JPanel JPanel3 = null;
   JScrollPane JScrollPane2 = null;
   JEditorPane editor = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;

   public ReadmeUI() {
      this.init();
   }

   public ReadmeUI(Applet applet) {
      this.applet = applet;
      this.init();
   }

   public void init() {
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 500, this.getPreferredSize().height + 375));
         this.setSize(this.getPreferredSize());
         Container container = this;
         this.setLayout(new BorderLayout());

         try {
            this.initVariables();
            this.setUpGUI(container);
            this.setUpProperties();
            this.setUpConnections();
         } catch (Exception var3) {
            this.showStatus("Error in init method", var3);
         }

         this.initialized = true;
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
      try {
         this.Readme.setEnabled(true);
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + this.Readme, var5);
      }

      try {
         this.JLabel9.setHorizontalAlignment(2);
         this.JLabel9.setForeground(new Color(-16777216));
         this.JLabel9.setHorizontalTextPosition(4);
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.JLabel9, var4);
      }

      this.JLabel9.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/readme.png", this.applet, true));
      this.JLabel9.setFont(UpdateManagerUtil.getFont());

      try {
         this.readmeLabel.setHorizontalAlignment(2);
         this.readmeLabel.setForeground(new Color(-16777216));
         this.readmeLabel.setHorizontalTextPosition(4);
         this.readmeLabel.setText("The Readme for Service Pack");
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.readmeLabel, var3);
      }

      this.readmeLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.editor.setEditable(false);
         this.editor.setBorder(new BevelBorder(1));
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.editor, var2);
      }
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.Readme = new JPanel();
      this.JLabel9 = new JLabel();
      this.readmeLabel = new JLabel();
      this.JSeparator3 = new JSeparator();
      this.JPanel3 = new JPanel();
      this.JScrollPane2 = new JScrollPane();
      this.editor = new JEditorPane();
      this.initializeParameters();
   }

   @Override
   public void setParameterObject(ParameterObject paramObj) {
      this.po = paramObj;
      this.initializeParameters();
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

   public void setConstraints(int x, int y, int width, int height, double wtX, double wtY, int anchor, int fill, Insets inset, int padX, int padY) {
      this.cons.gridx = x;
      this.cons.gridy = y;
      this.cons.gridwidth = width;
      this.cons.gridheight = height;
      this.cons.weightx = wtX;
      this.cons.weighty = wtY;
      this.cons.anchor = anchor;
      this.cons.fill = fill;
      this.cons.insets = inset;
      this.cons.ipadx = padX;
      this.cons.ipady = padY;
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new BorderLayout(5, 5));
      this.Top.add(this.Readme, "Center");
      this.Readme.setLayout(new GridBagLayout());
      this.inset = new Insets(20, 10, 10, 10);
      this.setConstraints(0, 0, 1, 1, 0.0, 0.0, 10, 3, this.inset, 0, 0);
      this.Readme.add(this.JLabel9, this.cons);
      this.inset = new Insets(20, 5, 10, 10);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.Readme.add(this.readmeLabel, this.cons);
      this.inset = new Insets(0, 10, 10, 10);
      this.setConstraints(0, 1, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.Readme.add(this.JSeparator3, this.cons);
      this.inset = new Insets(0, 10, 10, 10);
      this.setConstraints(0, 2, 2, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Readme.add(this.JPanel3, this.cons);
      this.JPanel3.setLayout(new BorderLayout(5, 5));
      this.JPanel3.add(this.JScrollPane2, "Center");
      this.JScrollPane2.getViewport().add(this.editor);
   }

   public void setUpConnections() {
   }

   public void showStatus(String message) {
      System.out.println("Internal Error :" + message);
   }

   public void showStatus(String message, Exception ex) {
      System.out.println("Internal Error :" + message);
      ex.printStackTrace();
   }

   public void setReadmeTitle(String title) {
      this.readmeLabel.setText(title);
   }
}
