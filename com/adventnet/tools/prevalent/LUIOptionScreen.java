package com.adventnet.tools.prevalent;

import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.io.File;
import java.io.Serializable;
import java.util.Properties;
import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.border.EtchedBorder;
import javax.swing.border.TitledBorder;

public class LUIOptionScreen extends JPanel {
   private boolean initialized = false;
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel1 = null;
   JRadioButton freeRadioButton = null;
   JRadioButton evalRadioButton = null;
   JRadioButton registerRadioButton = null;
   ButtonGroup buttonGroup = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;

   public void init() {
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 622, this.getPreferredSize().height + 325));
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
      return null;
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
   }

   public void setUpProperties() {
      try {
         this.JPanel1.setBorder(new TitledBorder(new EtchedBorder(0), "User Type", 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)));
      } catch (Exception var6) {
         this.showStatus("Exception while setting properties for bean " + this.JPanel1, var6);
      }

      try {
         this.JPanel1
            .setBorder(new TitledBorder(new EtchedBorder(0), ToolsUtils.getString("User Type"), 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)));
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + this.JPanel1, var5);
      }

      try {
         this.freeRadioButton.setText("Evaluation User");
         this.freeRadioButton.setFont(new Font("sansserif", 0, 12));
         this.freeRadioButton.setMnemonic('F');
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.freeRadioButton, var4);
      }

      this.freeRadioButton.setText(ToolsUtils.getString("Free User"));

      try {
         this.evalRadioButton.setText("Evaluation User");
         this.evalRadioButton.setFont(new Font("sansserif", 0, 12));
         this.evalRadioButton.setMnemonic('E');
         this.evalRadioButton.setSelected(true);
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.evalRadioButton, var3);
      }

      this.evalRadioButton.setText(ToolsUtils.getString("Evaluation User"));

      try {
         this.registerRadioButton.setText("Registered User");
         this.registerRadioButton.setFont(new Font("sansserif", 0, 12));
         this.registerRadioButton.setMnemonic('R');
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.registerRadioButton, var2);
      }

      this.registerRadioButton.setText(ToolsUtils.getString("Registered User"));
      this.buttonGroup.add(this.freeRadioButton);
      this.buttonGroup.add(this.evalRadioButton);
      this.buttonGroup.add(this.registerRadioButton);
   }

   public void initVariables() {
      this.Top = new JPanel();
      this.JPanel1 = new JPanel();
      this.freeRadioButton = new JRadioButton();
      this.evalRadioButton = new JRadioButton();
      this.registerRadioButton = new JRadioButton();
      this.buttonGroup = new ButtonGroup();
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new BorderLayout(5, 5));
      this.Top.add(this.JPanel1, "Center");
      this.JPanel1.setLayout(new GridBagLayout());
      String f = LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "Free.xml";
      File file = new File(f);
      if (file.exists()) {
         this.inset = new Insets(5, 5, 5, 5);
         this.setConstraints(0, 0, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
         this.JPanel1.add(this.freeRadioButton, this.cons);
         this.inset = new Insets(5, 5, 5, 5);
         this.setConstraints(0, 1, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
         this.JPanel1.add(this.evalRadioButton, this.cons);
         this.inset = new Insets(5, 5, 5, 5);
         this.setConstraints(0, 2, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
         this.JPanel1.add(this.registerRadioButton, this.cons);
      } else {
         this.inset = new Insets(5, 5, 5, 5);
         this.setConstraints(0, 0, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
         this.JPanel1.add(this.evalRadioButton, this.cons);
         this.inset = new Insets(5, 5, 5, 5);
         this.setConstraints(0, 1, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
         this.JPanel1.add(this.registerRadioButton, this.cons);
      }
   }

   public void setUpConnections() {
      LUIOptionScreen.evalRadioButton_registerRadioButton_conn evalRadioButton_registerRadioButton_conn1 = new LUIOptionScreen.evalRadioButton_registerRadioButton_conn(
         
      );
      this.freeRadioButton.addItemListener(evalRadioButton_registerRadioButton_conn1);
      this.evalRadioButton.addItemListener(evalRadioButton_registerRadioButton_conn1);
   }

   public void showStatus(String message) {
      System.out.println("Internal Error :" + message);
   }

   public void showStatus(String message, Exception ex) {
      System.out.println("Internal Error :" + message);
      ex.printStackTrace();
   }

   public LUIOptionScreen() {
      this.init();
   }

   public LUIOptionScreen(Applet applet) {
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

   class evalRadioButton_registerRadioButton_conn implements ItemListener, Serializable {
      @Override
      public void itemStateChanged(ItemEvent arg0) {
         if (!LUIOptionScreen.this.evalRadioButton.isSelected() && !LUIOptionScreen.this.freeRadioButton.isSelected()) {
            LUIGeneral.setNextButtonText("Next");
         } else {
            LUIGeneral.setNextButtonText("Finish");
         }
      }
   }
}
