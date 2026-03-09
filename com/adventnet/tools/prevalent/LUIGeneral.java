package com.adventnet.tools.prevalent;

import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.Serializable;
import java.net.URL;
import java.util.ArrayList;
import java.util.Properties;
import java.util.StringTokenizer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.border.BevelBorder;
import javax.swing.border.EmptyBorder;

public final class LUIGeneral extends JFrame {
   private boolean initialized = false;
   private Applet applet = null;
   private static final String[] param = new String[0];
   private boolean running = false;
   JPanel Top = null;
   JSeparator JSeparator1 = null;
   JLabel cardTitleLabel = null;
   JPanel JPanel2 = null;
   CardPanel cardPanel = null;
   ImageLabel imageLabel = null;
   JPanel JPanel1 = null;
   JButton previousButton = null;
   static JButton nextButton = null;
   JButton exitButton = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   private String lPath = "";
   String freeFilePath = LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "Free.xml";
   String evalFilePath = LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "StandardEvaluation.xml";
   private String title = null;
   private boolean vrtuser = false;
   private boolean validationOver = false;
   private boolean regScreencanexit = true;
   private String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";
   private Validation valid = null;
   private boolean checkForRegister = false;
   private boolean evalStandard = false;
   private String defaultEvalFilePath = null;

   public static void main(String[] args) {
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
         this.setSize(this.getPreferredSize().width + 567, this.getPreferredSize().height + 411);
         this.setTitle("LUIGeneral");
         Container container = this.getContentPane();
         container.setLayout(new BorderLayout());

         try {
            this.initVariables();
            this.setUpGUI(container);
            this.setUpProperties();
            this.setUpConnections();
         } catch (Exception var3) {
            this.showStatus("Error in init method", var3);
         }

         this.initialized = true;
         this.agreement(this.lPath);
      }
   }

   public String getParameter(String input) {
      return null;
   }

   public void setUpProperties() {
      boolean isHide = false;

      try {
         this.Top.setBorder(new EmptyBorder(5, 5, 5, 5));
      } catch (Exception var10) {
         this.showStatus("Exception while setting properties for bean " + this.Top, var10);
      }

      URL icon = this.getClass().getResource("/com/adventnet/tools/prevalent/images/adventneticon.png");
      if (icon != null) {
         this.setIconImage(new ImageIcon(icon).getImage());
      }

      this.setSize(new Dimension(600, 450));
      this.setResizable(false);
      this.setTitle(this.title);
      this.centerWindow(this);

      try {
         this.cardTitleLabel.setForeground(new Color(-16777216));
         this.cardTitleLabel.setHorizontalTextPosition(4);
         this.cardTitleLabel.setHorizontalAlignment(0);
         this.cardTitleLabel.setFont(new Font("Serif", 1, 14));
         this.cardTitleLabel.setText("  ");
      } catch (Exception var9) {
         this.showStatus("Exception while setting properties for bean " + this.cardTitleLabel, var9);
      }

      try {
         String[] cardPanelcardAndClassNames_array = new String[]{
            "AgreementPanel=com.adventnet.tools.prevalent.LUIAgreement",
            "RegisterPanel=com.adventnet.tools.prevalent.LUIRegisterDetails",
            "FirstScreen=com.adventnet.tools.prevalent.LUIFirstScreen",
            "FileScreen=com.adventnet.tools.prevalent.LUIFileScreen",
            "OptionScreen=com.adventnet.tools.prevalent.LUIOptionScreen"
         };
         this.cardPanel.setCardAndClassNames(cardPanelcardAndClassNames_array);
      } catch (Exception var8) {
         this.showStatus("Exception while setting properties for bean " + this.cardPanel, var8);
      }

      try {
         Indication indicate = Indication.getInstance();
         isHide = indicate.isAgreementHide();
      } catch (Exception var7) {
         isHide = false;
      }

      if (isHide) {
         this.cardPanel.showCard("OptionScreen");
      } else {
         this.cardPanel.showCard("AgreementPanel");
      }

      this.imageLabel.setImageIcon(Utility.findImage("./com/adventnet/tools/prevalent/images/license.png", this.applet, true));

      try {
         this.previousButton.setFont(new Font("Dialog", 0, 12));
         this.previousButton.setBorder(new BevelBorder(0));
         this.previousButton.setEnabled(false);
         this.previousButton.setText("Back");
         this.previousButton.setMnemonic(66);
      } catch (Exception var6) {
         this.showStatus("Exception while setting properties for bean " + this.previousButton, var6);
      }

      this.previousButton.setText(ToolsUtils.getString("Back"));

      try {
         nextButton.setFont(new Font("Dialog", 0, 12));
         nextButton.setBorder(new BevelBorder(0));
         nextButton.setEnabled(isHide);
         nextButton.setText("Next");
         nextButton.setMnemonic(78);
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + nextButton, var5);
      }

      nextButton.setText(ToolsUtils.getString("Next"));
      nextButton.getRootPane().setDefaultButton(nextButton);

      try {
         this.exitButton.setFont(new Font("SansSerif", 0, 12));
         this.exitButton.setText("Exit");
         this.exitButton.setHorizontalTextPosition(11);
         this.exitButton.setBorder(new BevelBorder(0));
         this.exitButton.setMnemonic('x');
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.exitButton, var4);
      }

      this.imageLabel.setBorder(new BevelBorder(1));
      this.exitButton.setText(ToolsUtils.getString("Exit"));
      this.exitButton.setPreferredSize(new Dimension(this.exitButton.getPreferredSize().width + 60, this.exitButton.getPreferredSize().height + 6));
      nextButton.setPreferredSize(new Dimension(nextButton.getPreferredSize().width + 54, nextButton.getPreferredSize().height + 6));
      this.previousButton.setPreferredSize(new Dimension(this.previousButton.getPreferredSize().width + 52, this.previousButton.getPreferredSize().height + 6));
      this.imageLabel.setPreferredSize(new Dimension(this.imageLabel.getPreferredSize().width + 4, this.imageLabel.getPreferredSize().height + 210));
      this.cardPanel.setPreferredSize(new Dimension(this.cardPanel.getPreferredSize().width + 847, this.cardPanel.getPreferredSize().height + 247));
   }

   public void initVariables() {
      this.Top = new JPanel();
      this.JSeparator1 = new JSeparator();
      this.cardTitleLabel = new JLabel();
      this.JPanel2 = new JPanel();
      this.cardPanel = new CardPanel(this.applet);
      this.imageLabel = new ImageLabel(this.applet);
      this.JPanel1 = new JPanel();
      this.previousButton = new JButton();
      nextButton = new JButton();
      this.exitButton = new JButton();
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(0, 2, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 3);
      this.Top.add(this.JSeparator1, this.cons);
      this.inset = new Insets(5, 5, 5, 0);
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.Top.add(this.cardTitleLabel, this.cons);
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(0, 1, 1, 1, 0.1, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.JPanel2, this.cons);
      this.JPanel2.setLayout(new BorderLayout(5, 5));
      this.JPanel2.add(this.cardPanel, "Center");
      this.cardPanel.setLayout(new CardLayout(5, 5));
      this.JPanel2.add(this.imageLabel, "West");
      this.imageLabel.setLayout(new FlowLayout(1, 5, 5));
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(0, 3, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.Top.add(this.JPanel1, this.cons);
      this.JPanel1.setLayout(new FlowLayout(2, 5, 5));
      this.JPanel1.add(this.previousButton);
      this.JPanel1.add(nextButton);
      this.JPanel1.add(this.exitButton);
   }

   public void setUpConnections() {
      LUIGeneral.previousButton_cardPanel_conn previousButton_cardPanel_conn1 = new LUIGeneral.previousButton_cardPanel_conn();
      this.previousButton.addActionListener(previousButton_cardPanel_conn1);
      LUIGeneral.JButton1_cardPanel_conn JButton1_cardPanel_conn1 = new LUIGeneral.JButton1_cardPanel_conn();
      nextButton.addActionListener(JButton1_cardPanel_conn1);
      LUIGeneral.exitButton_cardPanel_conn exitButton_cardPanel_conn1 = new LUIGeneral.exitButton_cardPanel_conn();
      this.exitButton.addActionListener(exitButton_cardPanel_conn1);
   }

   public static void acceptAgreement(boolean accept) {
      nextButton.setEnabled(accept);
   }

   public static void setNextButtonText(String txt) {
      nextButton.setText(ToolsUtils.getString(txt));
   }

   private JFrame getFrame() {
      return this;
   }

   public void showSecond(boolean bool) {
      this.checkForRegister = bool;
      this.init();
      LUIAgreement comp = (LUIAgreement)this.cardPanel.getCard("AgreementPanel");
      LUIRegisterDetails rDet = (LUIRegisterDetails)this.cardPanel.getCard("RegisterPanel");
      comp.acceptCheckBox.setSelected(true);
      this.previousButton.setEnabled(false);
      this.cardPanel.showCard("FirstScreen");
      this.setVisible(true);
      this.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent evt) {
            if (LUIGeneral.this.regScreencanexit) {
               System.exit(0);
            } else {
               LUIGeneral.this.setVisible(false);
            }
         }
      });
   }

   public void showStatus(String message) {
      System.out.println("Internal Error :" + message);
   }

   public void showStatus(String message, Exception ex) {
      System.out.println("Internal Error :" + message);
      ex.printStackTrace();
   }

   public LUIGeneral(String t, String path, Validation validate) {
      this.title = t;
      this.lPath = path;
      this.valid = validate;
      this.pack();
   }

   public LUIGeneral(String t, String path, Validation validate, String filePath, boolean policy) {
      this.title = t;
      this.lPath = path;
      this.valid = validate;
      this.evalStandard = policy;
      this.defaultEvalFilePath = filePath;
      this.pack();
   }

   private void licensePreviousAction() {
      String selectedCard = this.cardPanel.getSelectedCardName();
      if (selectedCard.equals("FirstScreen")) {
         nextButton.setText(ToolsUtils.getString("Next"));
         if (!this.evalStandard && !new File(this.freeFilePath).exists()) {
            java.awt.Component comp = this.cardPanel.getCard("AgreementPanel");
            ((LUIAgreement)comp).acceptCheckBox.setSelected(true);
            this.previousButton.setEnabled(false);
            this.cardPanel.showCard("AgreementPanel");
         } else {
            this.cardPanel.showCard("OptionScreen");
         }
      } else if (selectedCard.equals("RegisterPanel")) {
         nextButton.setText(ToolsUtils.getString("Next"));
         this.cardPanel.showCard("FirstScreen");
      } else if (selectedCard.equals("FileScreen")) {
         nextButton.setText(ToolsUtils.getString("Next"));
         this.cardPanel.showCard("FirstScreen");
      } else if (selectedCard.equals("OptionScreen")) {
         nextButton.setText(ToolsUtils.getString("Next"));
         java.awt.Component comp = this.cardPanel.getCard("AgreementPanel");
         ((LUIAgreement)comp).acceptCheckBox.setSelected(true);
         this.previousButton.setEnabled(false);
         this.cardPanel.showCard("AgreementPanel");
      }
   }

   private void licenseNextAction() {
      String selectedCard = this.cardPanel.getSelectedCardName();
      if (selectedCard.equals("AgreementPanel")) {
         LUIAgreement aPanel = (LUIAgreement)this.cardPanel.getSelectedCard();
         if (aPanel.acceptCheckBox.isSelected()) {
            this.previousButton.setEnabled(true);
            if (!this.evalStandard && !new File(this.freeFilePath).exists()) {
               this.cardPanel.showCard("FirstScreen");
            } else {
               LUIOptionScreen opt = (LUIOptionScreen)this.cardPanel.getCard("OptionScreen");
               if (opt.evalRadioButton.isSelected() || opt.freeRadioButton.isSelected()) {
                  nextButton.setText(ToolsUtils.getString("Finish"));
               }

               this.cardPanel.showCard("OptionScreen");
            }
         }
      } else if (selectedCard.equals("FirstScreen")) {
         LUIFirstScreen first = (LUIFirstScreen)this.cardPanel.getSelectedCard();
         if (first.oldCheckBox.isSelected()) {
            nextButton.setText(ToolsUtils.getString("Finish"));
            this.previousButton.setEnabled(true);
            this.cardPanel.showCard("RegisterPanel");
         } else {
            LUIFileScreen fileScreen = (LUIFileScreen)this.cardPanel.getCard("FileScreen");
            String licenseFile = first.fileTextField.getText().trim();
            fileScreen.userNameComboBox.removeAllItems();
            if (licenseFile.equals("")) {
               LUtil.showError("ERROR CODE : 544\n", "Enter License File path.", this.contactMesg, "Error", 544);
               return;
            }

            try {
               InputFileParser parser = new InputFileParser(licenseFile);
               DataClass data = parser.getDataClass();
               ArrayList userList = data.getUserList();
               int size = userList.size();

               for (int i = 0; i < size; i++) {
                  fileScreen.userNameComboBox.addItem(userList.get(i));
               }

               String companyName = null;
               if (size != -1) {
                  User user = data.getUserObject((String)userList.get(0));
                  companyName = user.getCompanyName();
               }

               if (companyName != null) {
                  fileScreen.companyNameTextField.setText(companyName);
               }
            } catch (Exception var11) {
               LUtil.showError("ERROR CODE : 545\n", "Enter a valid License File path.", this.contactMesg, "Error", 545);
               return;
            }

            nextButton.setText(ToolsUtils.getString("Finish"));
            this.previousButton.setEnabled(true);
            this.cardPanel.showCard("FileScreen");
         }
      } else if (selectedCard.equals("RegisterPanel")) {
         LUIRegisterDetails rDet = (LUIRegisterDetails)this.cardPanel.getSelectedCard();
         String userName = rDet.userNameTextField.getText().trim();
         String companyNamex = rDet.companyNameTextField.getText().trim();
         if (userName.equals("")) {
            LUtil.showError("ERROR CODE : 540\n", "Enter User Name", this.contactMesg, "Error", 540);
            return;
         }

         if (companyNamex.equals("")) {
            LUtil.showError("ERROR CODE : 541\n", "Enter Company Name", this.contactMesg, "Error", 541);
            return;
         }

         String licenseKey = rDet.keyTextField.getText().trim();
         StringBuffer buffer = new StringBuffer();
         StringTokenizer st = new StringTokenizer(licenseKey, "-");

         while (st.hasMoreTokens()) {
            buffer.append(st.nextToken());
         }

         licenseKey = buffer.toString();
         int length = licenseKey.length();
         if (licenseKey.equals("")) {
            LUtil.showError("ERROR CODE : 542\n", "Enter License Key", this.contactMesg, "Error", 542);
            return;
         }

         if (length != 24 && length != 20 && length != 23) {
            LUtil.showError("ERROR CODE : 543\n", "Enter proper License key", this.contactMesg, "Error", 543);
            return;
         }

         if (this.valid == null) {
            this.valid = Validation.getInstance();
         }

         boolean success = this.valid.doOldValidation(userName, companyNamex, null, "R", licenseKey, true);
         if (success) {
            this.validationOver = true;
            this.setVisible(false);
         }
      } else if (selectedCard.equals("FileScreen")) {
         LUIFirstScreen firstScreen = (LUIFirstScreen)this.cardPanel.getCard("FirstScreen");
         LUIFileScreen fileScreen = (LUIFileScreen)this.cardPanel.getSelectedCard();
         String licenseFile = firstScreen.fileTextField.getText().trim();
         String userNamex = (String)fileScreen.userNameComboBox.getSelectedItem();
         if (this.valid == null) {
            this.valid = Validation.getInstance();
         }

         if (this.checkForRegister) {
            boolean bool = this.valid.isRegisteredFile(licenseFile, userNamex, true);
            if (!bool) {
               return;
            }
         }

         boolean success = this.valid.doValidation(this.lPath, userNamex, licenseFile, true);
         if (success) {
            this.valid.copyLicenseFile(this.lPath, licenseFile);
            if (this.defaultEvalFilePath != null) {
               new File(this.defaultEvalFilePath).delete();
            }

            this.validationOver = true;
            this.setVisible(false);
         }
      } else if (selectedCard.equals("OptionScreen")) {
         LUIOptionScreen opt = (LUIOptionScreen)this.cardPanel.getSelectedCard();
         if (opt.registerRadioButton.isSelected()) {
            this.previousButton.setEnabled(true);
            this.cardPanel.showCard("FirstScreen");
         } else if (opt.evalRadioButton.isSelected()) {
            if (!new File(this.evalFilePath).exists()) {
               nextButton.setText("Next");
               this.previousButton.setEnabled(true);
               this.cardPanel.showCard("FirstScreen");
               return;
            }

            if (this.valid == null) {
               this.valid = Validation.getInstance();
            }

            boolean success = this.valid.doValidation(this.lPath, "Evaluation User", this.defaultEvalFilePath, true);
            if (success) {
               this.valid.copyLicenseFile(this.lPath, this.defaultEvalFilePath);
               new File(this.defaultEvalFilePath).delete();
               this.validationOver = true;
               this.setVisible(false);
            }
         } else {
            if (this.valid == null) {
               this.valid = Validation.getInstance();
            }

            boolean success = this.valid.doValidation(this.lPath, "Evaluation User", this.freeFilePath, true);
            if (success) {
               this.valid.copyLicenseFile(this.lPath, this.freeFilePath);
               this.validationOver = true;
               this.setVisible(false);
            }
         }
      }
   }

   private void agreement(String path) {
      String filePath = path + "LICENSE_AGREEMENT";
      File f = new File(filePath);
      if (!f.exists()) {
         try {
            Indication util = Indication.getInstance();
            f = util.getTheFile("LICENSE_AGREEMENT");
         } catch (Exception var7) {
            System.out.println("Error while reading license agreement");
         }
      }

      try {
         DataInputStream lData = new DataInputStream(new FileInputStream(f));

         String dataBuffer;
         while ((dataBuffer = lData.readLine()) != null) {
            LUIAgreement comp = (LUIAgreement)this.cardPanel.getCard("AgreementPanel");
            comp.agreementTextArea.append(dataBuffer + "\n");
         }
      } catch (Exception var8) {
         System.out.println("Unable to read agreement ");
      }
   }

   public boolean isVRTUser() {
      return this.vrtuser;
   }

   public boolean isValidationOk() {
      return this.validationOver;
   }

   public void setValidation(boolean b) {
      this.validationOver = b;
      this.regScreencanexit = false;
   }

   private void centerWindow(java.awt.Component comp) {
      Dimension dim = Toolkit.getDefaultToolkit().getScreenSize();
      Point screenCenter = new Point(dim.width / 2, dim.height / 2);
      int x = screenCenter.x - comp.getSize().width / 2;
      int y = screenCenter.y - comp.getSize().height / 2;
      if (x < 0) {
         x = 0;
      }

      if (y < 0) {
         y = 0;
      }

      comp.setLocation(x, y);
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

   public void setProperties(Properties props) {
   }

   public LUIGeneral() {
      this.pack();
   }

   public LUIGeneral(Applet applet) {
      this.applet = applet;
      this.pack();
   }

   public Validation getValidation() {
      return this.valid;
   }

   class JButton1_cardPanel_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         LUIGeneral.this.licenseNextAction();
      }
   }

   class exitButton_cardPanel_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         if (LUIGeneral.this.regScreencanexit) {
            System.exit(0);
            LUIGeneral.this.validationOver = true;
         } else {
            LUIGeneral.this.setVisible(false);
            LUIGeneral.this.validationOver = true;
         }
      }
   }

   class previousButton_cardPanel_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         LUIGeneral.this.licensePreviousAction();
      }
   }
}
