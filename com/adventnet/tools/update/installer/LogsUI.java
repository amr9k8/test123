package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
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
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.border.BevelBorder;

public class LogsUI extends JPanel implements ParameterChangeListener {
   private boolean initialized = false;
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel logsPanel = null;
   JLabel logsImageLabel = null;
   JLabel logsLabel = null;
   JSeparator JSeparator3 = null;
   JPanel JPanel3 = null;
   JScrollPane logsScrollPane = null;
   JTextArea logsTextArea = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;

   public void init() {
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 549, this.getPreferredSize().height + 396));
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
         this.logsPanel.setEnabled(true);
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + this.logsPanel, var5);
      }

      try {
         this.logsImageLabel.setHorizontalAlignment(2);
         this.logsImageLabel.setForeground(new Color(-16777216));
         this.logsImageLabel.setHorizontalTextPosition(4);
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.logsImageLabel, var4);
      }

      this.logsImageLabel.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/readme.png", this.applet, true));
      this.logsImageLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.logsLabel.setHorizontalAlignment(2);
         this.logsLabel.setForeground(new Color(-16777216));
         this.logsLabel.setHorizontalTextPosition(4);
         this.logsLabel.setText(CommonUtil.getString("Installed files"));
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.logsLabel, var3);
      }

      this.logsLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.logsTextArea.setEditable(false);
         this.logsTextArea.setBorder(new BevelBorder(1));
         this.logsTextArea.setText("");
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.logsTextArea, var2);
      }
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.logsPanel = new JPanel();
      this.logsImageLabel = new JLabel();
      this.logsLabel = new JLabel();
      this.JSeparator3 = new JSeparator();
      this.JPanel3 = new JPanel();
      this.logsScrollPane = new JScrollPane();
      this.logsTextArea = new JTextArea();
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
   public void setParameterObject(ParameterObject paramObj) {
      this.po = paramObj;
      this.initializeParameters();
   }

   @Override
   public void parameterChanged(ParameterObject paramObj) {
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new BorderLayout(5, 5));
      this.Top.add(this.logsPanel, "Center");
      this.logsPanel.setLayout(new GridBagLayout());
      this.inset = new Insets(20, 10, 10, 10);
      this.setConstraints(0, 0, 1, 1, 0.0, 0.0, 10, 3, this.inset, 0, 0);
      this.logsPanel.add(this.logsImageLabel, this.cons);
      this.inset = new Insets(20, 5, 10, 10);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.logsPanel.add(this.logsLabel, this.cons);
      this.inset = new Insets(0, 10, 10, 10);
      this.setConstraints(0, 1, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.logsPanel.add(this.JSeparator3, this.cons);
      this.inset = new Insets(0, 10, 10, 10);
      this.setConstraints(0, 2, 2, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.logsPanel.add(this.JPanel3, this.cons);
      this.JPanel3.setLayout(new BorderLayout(5, 5));
      this.JPanel3.add(this.logsScrollPane, "Center");
      this.logsScrollPane.getViewport().add(this.logsTextArea);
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

   public LogsUI() {
      this.init();
   }

   public LogsUI(Applet applet) {
      this.applet = applet;
      this.init();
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
}
