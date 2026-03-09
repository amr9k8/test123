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
import java.util.Properties;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.BevelBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.EtchedBorder;
import javax.swing.border.TitledBorder;

public class LUIRegisterDetails extends JPanel {
   private boolean initialized = false;
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel1 = null;
   JLabel userLabel = null;
   JTextField userNameTextField = null;
   JLabel companyLabel = null;
   JTextField companyNameTextField = null;
   JLabel JLabel1 = null;
   JTextField keyTextField = null;
   JTextArea JLabel11 = null;
   JLabel JLabel3 = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;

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

   public void init() {
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 554, this.getPreferredSize().height + 390));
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

   public void setUpProperties() {
      try {
         this.Top.setBorder(new TitledBorder(new EtchedBorder(0), "Licensee Details", 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)));
      } catch (Exception var11) {
         this.showStatus("Exception while setting properties for bean " + this.Top, var11);
      }

      try {
         this.Top
            .setBorder(new TitledBorder(new EtchedBorder(0), ToolsUtils.getString("Licensee Details"), 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)));
      } catch (Exception var10) {
         this.showStatus("Exception while setting properties for bean " + this.Top, var10);
      }

      try {
         this.JPanel1.setBorder(new EmptyBorder(0, 0, 0, 0));
      } catch (Exception var9) {
         this.showStatus("Exception while setting properties for bean " + this.JPanel1, var9);
      }

      try {
         this.userLabel.setHorizontalAlignment(2);
         this.userLabel.setFont(new Font("SansSerif", 0, 12));
         this.userLabel.setForeground(new Color(-16777216));
         this.userLabel.setHorizontalTextPosition(4);
         this.userLabel.setDisplayedMnemonic('U');
         this.userLabel.setText("User Name");
         this.userLabel.setLabelFor(this.userNameTextField);
      } catch (Exception var8) {
         this.showStatus("Exception while setting properties for bean " + this.userLabel, var8);
      }

      this.userLabel.setText(ToolsUtils.getString("User Name"));

      try {
         this.userNameTextField.setHorizontalAlignment(2);
         this.userNameTextField.setFont(new Font("SansSerif", 0, 12));
         this.userNameTextField.setBorder(new BevelBorder(1));
         this.userNameTextField.setEditable(true);
         this.userNameTextField.setEnabled(true);
      } catch (Exception var7) {
         this.showStatus("Exception while setting properties for bean " + this.userNameTextField, var7);
      }

      try {
         this.companyLabel.setHorizontalAlignment(2);
         this.companyLabel.setFont(new Font("SansSerif", 0, 12));
         this.companyLabel.setForeground(new Color(-16777216));
         this.companyLabel.setHorizontalTextPosition(4);
         this.companyLabel.setText("Company Name");
         this.companyLabel.setDisplayedMnemonic('C');
         this.companyLabel.setLabelFor(this.companyNameTextField);
      } catch (Exception var6) {
         this.showStatus("Exception while setting properties for bean " + this.companyLabel, var6);
      }

      this.companyLabel.setText(ToolsUtils.getString("Company Name"));

      try {
         this.companyNameTextField.setHorizontalAlignment(2);
         this.companyNameTextField.setFont(new Font("SansSerif", 0, 12));
         this.companyNameTextField.setBorder(new BevelBorder(1));
         this.companyNameTextField.setEditable(true);
         this.companyNameTextField.setEnabled(true);
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + this.companyNameTextField, var5);
      }

      try {
         this.JLabel1.setForeground(new Color(-16777216));
         this.JLabel1.setFont(new Font("sansserif", 0, 12));
         this.JLabel1.setText("License Key");
         this.JLabel1.setDisplayedMnemonic('L');
         this.JLabel1.setLabelFor(this.keyTextField);
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.JLabel1, var4);
      }

      this.JLabel1.setText(ToolsUtils.getString("License Key"));

      try {
         this.keyTextField.setHorizontalAlignment(2);
         this.keyTextField.setFont(new Font("SansSerif", 0, 12));
         this.keyTextField.setBorder(new BevelBorder(1));
         this.keyTextField.setEditable(true);
         this.keyTextField.setEnabled(true);
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.keyTextField, var3);
      }

      try {
         this.JLabel11.setFont(new Font("SansSerif", 0, 12));
         this.JLabel11.setForeground(new Color(-16777216));
         this.JLabel11.setBackground(new Color(-3355444));
         this.JLabel11.setLineWrap(true);
         this.JLabel11.setDoubleBuffered(true);
         this.JLabel11.setWrapStyleWord(true);
         this.JLabel11.setText("Specify the following details and provide the License key.");
         this.JLabel11.setEditable(false);
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.JLabel11, var2);
      }

      this.JLabel11.setText(ToolsUtils.getString("Specify the following details and provide the License key."));
   }

   public void initVariables() {
      this.Top = new JPanel();
      this.JPanel1 = new JPanel();
      this.userLabel = new JLabel();
      this.userNameTextField = new JTextField();
      this.companyLabel = new JLabel();
      this.companyNameTextField = new JTextField();
      this.JLabel1 = new JLabel();
      this.keyTextField = new JTextField();
      this.JLabel11 = new JTextArea();
      this.JLabel3 = new JLabel();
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
      this.Top.add(this.JPanel1, "Center");
      this.JPanel1.setLayout(new GridBagLayout());
      this.inset = new Insets(15, 10, 5, 5);
      this.setConstraints(0, 1, 1, 1, 0.0, 0.0, 13, 2, this.inset, 0, 0);
      this.JPanel1.add(this.userLabel, this.cons);
      this.inset = new Insets(5, 10, 5, 5);
      this.setConstraints(0, 2, 1, 1, 0.1, 0.0, 10, 2, this.inset, 50, 0);
      this.JPanel1.add(this.userNameTextField, this.cons);
      this.inset = new Insets(5, 10, 5, 5);
      this.setConstraints(0, 3, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.companyLabel, this.cons);
      this.inset = new Insets(5, 10, 0, 5);
      this.setConstraints(0, 4, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.companyNameTextField, this.cons);
      this.inset = new Insets(5, 10, 5, 5);
      this.setConstraints(0, 5, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.JLabel1, this.cons);
      this.inset = new Insets(5, 10, 5, 5);
      this.setConstraints(0, 6, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.keyTextField, this.cons);
      this.inset = new Insets(20, 10, 5, 5);
      this.setConstraints(0, 0, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.JLabel11, this.cons);
      this.inset = new Insets(0, 0, 0, 0);
      this.setConstraints(1, 1, 1, 1, 0.0, 0.0, 10, 0, this.inset, 80, 0);
      this.JPanel1.add(this.JLabel3, this.cons);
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

   public void setProperties(Properties props) {
   }

   public LUIRegisterDetails() {
      this.init();
   }

   public LUIRegisterDetails(Applet applet) {
      this.applet = applet;
      this.init();
   }
}
