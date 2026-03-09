package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

public class LicenseUI extends JDialog {
   private static final long serialVersionUID = -6182236567879270876L;
   private static final Logger LOGGER = Logger.getLogger(LicenseUI.class.getName());
   private boolean initialized = false;
   private StringBuilder licenseBuilder = new StringBuilder();
   private JFrame licenseFrame = new JFrame();
   private JFrame parentFrame = null;
   private JPanel headerPanel = new JPanel();
   private JPanel footerPanel = new JPanel();
   private JPanel footerButtonPanel = new JPanel();
   private JLabel headingLabel = new JLabel();
   private JTextArea licenseArea = new JTextArea(20, 60);
   private JTextArea descriptionArea = new JTextArea();
   private JButton agreeButton = new JButton();
   private JButton disagreeButton = new JButton();
   private JScrollPane licensePane = null;
   private GridBagConstraints cons = new GridBagConstraints();
   private Map<String, String> userInformation = UpdateManagerUtil.getUserInformation();
   private static final Insets LICENSE_INSETS = new Insets(5, 10, 5, 5);

   public LicenseUI(StringBuilder licenseBuilder, JFrame parentFrame) {
      this.licenseBuilder = licenseBuilder;
      this.parentFrame = parentFrame;
      this.pack();
   }

   @Override
   public void setVisible(boolean visible) {
      if (visible) {
         this.init();
      }

      super.setVisible(visible);
   }

   private void init() {
      if (!this.initialized) {
         this.licenseFrame.setSize(this.licenseFrame.getPreferredSize().width + 800, this.licenseFrame.getPreferredSize().height + 450);
         Assorted.positionTheWindow(this.licenseFrame, "Center");
         this.licenseFrame.setResizable(true);
         this.licenseFrame.setTitle(CommonUtil.getString(MessageConstants.EULA_TITLE).toUpperCase(Locale.ENGLISH));
         this.initComponents();
         Container container = this.licenseFrame.getContentPane();
         container.setLayout(new BorderLayout());
         container.add(this.headerPanel, "First");
         container.add(this.licensePane, "Center");
         container.add(this.footerPanel, "Last");
         this.initActions();
         this.licenseFrame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent evt) {
               LicenseUI.this.licenseFrame.setVisible(false);
               LicenseUI.LOGGER.log(Level.INFO, "Pressed Exit button");
               System.exit(0);
            }
         });
         this.licenseFrame.pack();
         this.licenseFrame.setVisible(true);
         this.parentFrame.setEnabled(false);
         this.initialized = true;
      }
   }

   private void initComponents() {
      this.headerPanel.setLayout(new GridBagLayout());
      this.headerPanel.setBackground(Color.white);
      this.headingLabel.setFont(new Font(UpdateManagerUtil.getBoldFont().getFontName(), 1, 15));
      this.headingLabel.setText(CommonUtil.getString(MessageConstants.EULA_TITLE).toUpperCase(Locale.ENGLISH));
      this.headingLabel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
      this.setConstraints(1, 1, 1, 1, 0.1, 0.0, 10, 2, LICENSE_INSETS, 0, 0);
      this.headerPanel.add(this.headingLabel, this.cons);
      this.descriptionArea.setFont(new Font(UpdateManagerUtil.getBoldFont().getFontName(), 1, 13));
      this.descriptionArea.setText(CommonUtil.getString(MessageConstants.EULA_DESCRIPTION));
      this.descriptionArea.setEditable(false);
      this.descriptionArea.setLineWrap(true);
      this.descriptionArea.setWrapStyleWord(true);
      this.setConstraints(1, 2, 1, 1, 0.1, 0.0, 10, 2, LICENSE_INSETS, 0, 0);
      this.headerPanel.add(this.descriptionArea, this.cons);
      this.licenseArea.setEditable(false);
      this.licenseArea.setText(this.licenseBuilder.toString());
      this.licenseArea.setFont(new Font(UpdateManagerUtil.getFont().getFontName(), 0, 14));
      this.licenseArea.setMargin(new Insets(20, 20, 10, 10));
      this.licenseArea.setLineWrap(true);
      this.licenseArea.setWrapStyleWord(true);
      this.licensePane = new JScrollPane(this.licenseArea);
      this.licensePane.setVerticalScrollBarPolicy(22);
      this.licensePane.setHorizontalScrollBarPolicy(31);
      this.licensePane.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
      this.footerPanel.setLayout(new GridBagLayout());
      this.footerPanel.setBackground(Color.white);
      this.setConstraints(1, 1, 1, 1, 0.1, 0.0, 10, 2, LICENSE_INSETS, 0, 0);
      this.footerButtonPanel.setLayout(new FlowLayout(2, 5, 5));
      this.agreeButton.setFont(new Font(UpdateManagerUtil.getFont().getFontName(), 0, 13));
      this.agreeButton.setText(CommonUtil.getString(MessageConstants.EULA_AGREE_BUTTON));
      this.agreeButton.setMargin(new Insets(5, 40, 5, 40));
      this.agreeButton.setFocusPainted(false);
      this.agreeButton.setCursor(new Cursor(12));
      this.disagreeButton.setFont(new Font(UpdateManagerUtil.getFont().getFontName(), 0, 13));
      this.disagreeButton.setText(CommonUtil.getString(MessageConstants.EULA_DISAGREE_BUTTON));
      this.disagreeButton.setMargin(new Insets(5, 40, 5, 40));
      this.disagreeButton.setCursor(new Cursor(12));
      this.footerButtonPanel.add(this.agreeButton);
      this.footerButtonPanel.add(Box.createRigidArea(new Dimension(5, 0)));
      this.footerButtonPanel.add(this.disagreeButton);
      this.footerButtonPanel.setBackground(Color.white);
      this.footerPanel.add(this.footerButtonPanel, this.cons);
   }

   private void initActions() {
      this.agreeButton.addActionListener(new LicenseUI.AgreeAction());
      this.disagreeButton.addActionListener(new LicenseUI.DisagreeAction());
      this.agreeButton.getInputMap(2).put(KeyStroke.getKeyStroke(65, 0), "Agree");
      this.agreeButton.getActionMap().put("Agree", new AbstractAction("Agree") {
         private static final long serialVersionUID = 3462990746197172390L;

         @Override
         public void actionPerformed(ActionEvent evt) {
            LicenseUI.this.agreeAction();
         }
      });
      this.disagreeButton.getInputMap(2).put(KeyStroke.getKeyStroke(68, 0), "Disagree");
      this.disagreeButton.getActionMap().put("Disagree", new AbstractAction("Disagree") {
         private static final long serialVersionUID = -4749648519801168298L;

         @Override
         public void actionPerformed(ActionEvent evt) {
            LicenseUI.this.disagreeAction();
         }
      });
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

   private void agreeAction() {
      String userName = this.userInformation.get("USERNAME");
      userName = userName != null && !userName.trim().isEmpty() ? userName : "";

      try {
         UpdateManagerUtil.audit("User " + userName + " has agreed to the license terms and conditions.");
      } catch (Exception var3) {
         LOGGER.log(Level.WARNING, var3.getMessage(), (Throwable)var3);
      }

      this.licenseFrame.setVisible(false);
      this.setVisible(false);
      this.parentFrame.setEnabled(true);
   }

   private void disagreeAction() {
      String userName = this.userInformation.get("USERNAME");
      userName = userName != null && !userName.trim().isEmpty() ? userName : "";
      int choice = JOptionPane.showConfirmDialog(this.licenseFrame, CommonUtil.getString(MessageConstants.EULA_UI_EXIT_MESSAGE), "Error", 0);
      if (choice == 0) {
         try {
            UpdateManagerUtil.audit("User " + userName + " has disagreed the license terms and conditions.");
         } catch (Exception var4) {
            LOGGER.log(Level.WARNING, var4.getMessage(), (Throwable)var4);
         }

         System.exit(1);
      }
   }

   private class AgreeAction implements ActionListener {
      private AgreeAction() {
      }

      @Override
      public void actionPerformed(ActionEvent event) {
         LicenseUI.this.agreeAction();
      }
   }

   private class DisagreeAction implements ActionListener {
      private DisagreeAction() {
      }

      @Override
      public void actionPerformed(ActionEvent event) {
         LicenseUI.this.disagreeAction();
      }
   }
}
