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
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.BevelBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.EtchedBorder;
import javax.swing.border.TitledBorder;

public class LUIFileScreen extends JPanel {
   private boolean initialized = false;
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel1 = null;
   JLabel userLabel = null;
   JLabel companyLabel = null;
   JTextField companyNameTextField = null;
   JComboBox userNameComboBox = null;
   JLabel JLabel2 = null;
   JTextArea JLabel1 = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;

   public void init() {
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 557, this.getPreferredSize().height + 357));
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
         this.Top.setBorder(new TitledBorder(new EtchedBorder(0), "Licensee Details", 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)));
      } catch (Exception var9) {
         this.showStatus("Exception while setting properties for bean " + this.Top, var9);
      }

      try {
         this.Top
            .setBorder(new TitledBorder(new EtchedBorder(0), ToolsUtils.getString("Licensee Details"), 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)));
      } catch (Exception var8) {
         this.showStatus("Exception while setting properties for bean " + this.Top, var8);
      }

      try {
         this.JPanel1.setBorder(new EmptyBorder(0, 0, 0, 0));
      } catch (Exception var7) {
         this.showStatus("Exception while setting properties for bean " + this.JPanel1, var7);
      }

      try {
         this.userLabel.setHorizontalAlignment(2);
         this.userLabel.setFont(new Font("SansSerif", 0, 12));
         this.userLabel.setForeground(new Color(-16777216));
         this.userLabel.setHorizontalTextPosition(4);
         this.userLabel.setDisplayedMnemonic('U');
         this.userLabel.setText("User Name");
      } catch (Exception var6) {
         this.showStatus("Exception while setting properties for bean " + this.userLabel, var6);
      }

      this.userLabel.setText(ToolsUtils.getString("User Name"));

      try {
         this.companyLabel.setHorizontalAlignment(2);
         this.companyLabel.setFont(new Font("SansSerif", 0, 12));
         this.companyLabel.setForeground(new Color(-16777216));
         this.companyLabel.setHorizontalTextPosition(4);
         this.companyLabel.setText("Company Name");
         this.companyLabel.setDisplayedMnemonic('C');
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + this.companyLabel, var5);
      }

      this.companyLabel.setText(ToolsUtils.getString("Company Name"));

      try {
         this.companyNameTextField.setHorizontalAlignment(2);
         this.companyNameTextField.setFont(new Font("SansSerif", 0, 12));
         this.companyNameTextField.setBorder(new BevelBorder(1));
         this.companyNameTextField.setEnabled(false);
         this.companyNameTextField.setEditable(false);
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.companyNameTextField, var4);
      }

      try {
         this.userNameComboBox.setFont(new Font("sansserif", 0, 12));
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.userNameComboBox, var3);
      }

      try {
         this.JLabel1.setFont(new Font("SansSerif", 0, 12));
         this.JLabel1.setForeground(new Color(-16777216));
         this.JLabel1.setBackground(new Color(-3355444));
         this.JLabel1.setOpaque(false);
         this.JLabel1.setLineWrap(true);
         this.JLabel1.setWrapStyleWord(true);
         this.JLabel1.setDoubleBuffered(true);
         this.JLabel1
            .setText(
               "The list of User Names for whom the license file is authorized is listed here. Select the User Name with which you want to register this installation copy."
            );
         this.JLabel1.setEditable(false);
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.JLabel1, var2);
      }

      this.JLabel1
         .setText(
            ToolsUtils.getString(
               "The list of User Names for whom the license file is authorized is listed here. Select the User Name with which you want to register this installation copy."
            )
         );
   }

   public void initVariables() {
      this.Top = new JPanel();
      this.JPanel1 = new JPanel();
      this.userLabel = new JLabel();
      this.companyLabel = new JLabel();
      this.companyNameTextField = new JTextField();
      this.userNameComboBox = new JComboBox();
      this.JLabel2 = new JLabel();
      this.JLabel1 = new JTextArea();
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new BorderLayout(5, 5));
      this.Top.add(this.JPanel1, "Center");
      this.JPanel1.setLayout(new GridBagLayout());
      this.inset = new Insets(15, 10, 5, 5);
      this.setConstraints(0, 1, 1, 1, 0.1, 0.0, 13, 2, this.inset, 0, 0);
      this.JPanel1.add(this.userLabel, this.cons);
      this.inset = new Insets(5, 10, 5, 5);
      this.setConstraints(0, 3, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.companyLabel, this.cons);
      this.inset = new Insets(5, 10, 0, 5);
      this.setConstraints(0, 4, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.companyNameTextField, this.cons);
      this.inset = new Insets(20, 10, 5, 5);
      this.setConstraints(0, 2, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.userNameComboBox, this.cons);
      this.inset = new Insets(0, 0, 0, 0);
      this.setConstraints(1, 3, 1, 1, 0.0, 0.0, 10, 2, this.inset, 80, 0);
      this.JPanel1.add(this.JLabel2, this.cons);
      this.inset = new Insets(15, 10, 5, 5);
      this.setConstraints(0, 0, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.JLabel1, this.cons);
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

   public LUIFileScreen() {
      this.init();
   }

   public LUIFileScreen(Applet applet) {
      this.applet = applet;
      this.init();
   }
}
