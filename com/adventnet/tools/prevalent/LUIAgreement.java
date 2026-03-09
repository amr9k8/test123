package com.adventnet.tools.prevalent;

import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.io.Serializable;
import java.util.Properties;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

public class LUIAgreement extends JPanel {
   private boolean initialized = false;
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel firstPanel = null;
   JCheckBox acceptCheckBox = null;
   JScrollPane agreementScrollPane = null;
   JTextArea agreementTextArea = null;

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
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 410, this.getPreferredSize().height + 333));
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
         this.acceptCheckBox.setFont(new Font("SansSerif", 0, 12));
         this.acceptCheckBox.setHorizontalTextPosition(4);
         this.acceptCheckBox.setText("I accept the License Agreement");
         this.acceptCheckBox.setMnemonic('I');
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.acceptCheckBox, var3);
      }

      this.acceptCheckBox.setText(ToolsUtils.getString("I accept the License Agreement"));

      try {
         this.agreementTextArea.setWrapStyleWord(true);
         this.agreementTextArea.setEditable(false);
         this.agreementTextArea.setLineWrap(true);
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.agreementTextArea, var2);
      }

      this.agreementScrollPane
         .setPreferredSize(new Dimension(this.agreementScrollPane.getPreferredSize().width + 15, this.agreementScrollPane.getPreferredSize().height + 144));
      this.acceptCheckBox.setPreferredSize(new Dimension(this.acceptCheckBox.getPreferredSize().width + 28, this.acceptCheckBox.getPreferredSize().height + 0));
      this.firstPanel.setPreferredSize(new Dimension(this.firstPanel.getPreferredSize().width + 10, this.firstPanel.getPreferredSize().height + 10));
   }

   public void initVariables() {
      this.Top = new JPanel();
      this.firstPanel = new JPanel();
      this.acceptCheckBox = new JCheckBox();
      this.agreementScrollPane = new JScrollPane();
      this.agreementTextArea = new JTextArea();
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new BorderLayout(5, 5));
      this.Top.add(this.firstPanel, "Center");
      this.firstPanel.setLayout(new BorderLayout(5, 5));
      this.firstPanel.add(this.acceptCheckBox, "South");
      this.firstPanel.add(this.agreementScrollPane, "Center");
      this.agreementScrollPane.getViewport().add(this.agreementTextArea);
   }

   public void setUpConnections() {
      LUIAgreement.acceptCheckBox_agreementTextArea_conn acceptCheckBox_agreementTextArea_conn1 = new LUIAgreement.acceptCheckBox_agreementTextArea_conn();
      this.acceptCheckBox.addItemListener(acceptCheckBox_agreementTextArea_conn1);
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

   public LUIAgreement() {
      this.init();
   }

   public LUIAgreement(Applet applet) {
      this.applet = applet;
      this.init();
   }

   class acceptCheckBox_agreementTextArea_conn implements ItemListener, Serializable {
      @Override
      public void itemStateChanged(ItemEvent arg0) {
         int i = arg0.getStateChange();
         if (i == 1) {
            LUIGeneral.acceptAgreement(true);
         } else if (i == 2) {
            LUIGeneral.acceptAgreement(false);
         }
      }
   }
}
