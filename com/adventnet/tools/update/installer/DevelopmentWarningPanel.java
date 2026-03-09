package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.UIManager;

public class DevelopmentWarningPanel extends JPanel {
   private static final Logger LOGGER = Logger.getLogger(DevelopmentWarningPanel.class.getName());
   private static final Color DEFAULT_BACKGROUND_COLOR = UIManager.getColor("Panel.background");
   private static final long serialVersionUID = -4731383341635089045L;
   private boolean initialized = false;
   JPanel topPanel = new JPanel();
   JPanel buttonPanel = new JPanel();
   JLabel alertIconLabel = new JLabel();
   JLabel alertLabel = new JLabel();
   JLabel contextLabel = new JLabel();
   JTextArea alertDescription = new JTextArea();
   JTextArea advancedDescription = new JTextArea();
   JButton exitButton = new JButton();
   JButton advancedButton = new JButton();
   JButton proceedButton = new JButton();
   JSeparator jSeparator = new JSeparator();
   GridBagConstraints cons = new GridBagConstraints();
   static final Insets ICON_INSETS = new Insets(5, 15, 5, 5);
   static final Insets LABEL_INSETS = new Insets(15, 10, 5, 5);
   static final Insets TEXT_INSETS = new Insets(5, 10, 5, 5);

   public DevelopmentWarningPanel(DevelopmentWarningPanel.Context context) {
      this.init(context);
   }

   private void init(DevelopmentWarningPanel.Context context) {
      if (!this.initialized) {
         this.initContainer();
         this.initComponents(context);
         this.setLayout(new BorderLayout());
         this.add(this.topPanel);
         this.initActions(context);
         this.initialized = true;
      }
   }

   void initComponents(DevelopmentWarningPanel.Context context) {
      this.alertIconLabel.setHorizontalAlignment(2);
      this.alertIconLabel.setFont(UpdateManagerUtil.getFont());
      this.alertIconLabel.setForeground(Color.BLACK);
      this.alertIconLabel.setHorizontalTextPosition(4);
      this.alertIconLabel.setVerticalTextPosition(0);
      this.alertIconLabel.setVerticalAlignment(0);
      this.alertIconLabel.setIcon(Utility.findImage("com/adventnet/tools/update/installer/images/n_warning.png", null, true));
      this.alertLabel.setHorizontalAlignment(2);
      this.alertLabel.setForeground(new Color(229, 164, 47));
      this.alertLabel.setHorizontalTextPosition(4);
      this.alertLabel.setText(CommonUtil.getString(MessageConstants.SELF_SIGNED_WARNING_HEADER).toUpperCase());
      this.alertLabel.setFont(new Font(UpdateManagerUtil.getBoldFont().getFontName(), 1, 14));
      this.contextLabel.setHorizontalAlignment(0);
      this.contextLabel.setForeground(Color.BLACK);
      this.contextLabel.setHorizontalTextPosition(0);
      this.contextLabel.setFont(new Font(UpdateManagerUtil.getBoldFont().getFontName(), 1, 14));
      if (context == DevelopmentWarningPanel.Context.CERTIFICATE) {
         this.contextLabel.setText(CommonUtil.getString(MessageConstants.SELF_SIGNED_CERTIFICATE_WARNING_TITLE).toUpperCase());
         this.alertDescription.setText(CommonUtil.getString(MessageConstants.IMPORT_SELF_SIGNED_CERTIFICATE));
      } else if (context == DevelopmentWarningPanel.Context.PATCH) {
         this.contextLabel.setText(CommonUtil.getString(MessageConstants.SELF_SIGNED_PATCH_WARNING_TITLE).toUpperCase());
         this.alertDescription.setText(CommonUtil.getString(MessageConstants.SELF_SIGNED_WARNING_MESSAGE));
      }

      this.alertDescription.setFont(UpdateManagerUtil.getFont());
      this.alertDescription.setForeground(Color.BLACK);
      this.alertDescription.setBackground(DEFAULT_BACKGROUND_COLOR);
      this.alertDescription.setLineWrap(true);
      this.alertDescription.setWrapStyleWord(true);
      this.alertDescription.setEditable(false);
      this.advancedDescription.setFont(UpdateManagerUtil.getFont());
      this.advancedDescription.setForeground(Color.BLACK);
      this.advancedDescription.setBackground(DEFAULT_BACKGROUND_COLOR);
      this.advancedDescription.setLineWrap(true);
      this.advancedDescription.setWrapStyleWord(true);
      this.advancedDescription.setEditable(false);
      this.advancedDescription.setText(CommonUtil.getString(MessageConstants.ACCEPT_RISKS_MESSAGE));
      this.advancedDescription.setVisible(false);
      this.jSeparator.setVisible(false);
      this.exitButton.setFont(new Font("SansSerif", 0, 12));
      this.exitButton.setHorizontalTextPosition(4);
      this.exitButton.setText(CommonUtil.getString(MessageConstants.EXIT) + " (" + CommonUtil.getString(MessageConstants.RECOMMENDED) + ")");
      this.advancedButton.setFont(new Font("SansSerif", 0, 12));
      this.advancedButton.setHorizontalTextPosition(4);
      this.advancedButton.setText(CommonUtil.getString(MessageConstants.ADVANCED));
      this.proceedButton.setFont(new Font("SansSerif", 0, 12));
      this.proceedButton.setHorizontalTextPosition(4);
      this.proceedButton.setText(CommonUtil.getString(MessageConstants.PROCEED));
   }

   void initContainer() {
      this.topPanel.setLayout(new GridBagLayout());
      this.setConstraints(0, 0, 2, 1, 0.1, 0.0, 10, 1, LABEL_INSETS, 0, 0);
      this.topPanel.add(this.contextLabel, this.cons);
      this.setConstraints(0, 1, 1, 2, 0.0, 0.0, 10, 1, ICON_INSETS, 0, 0);
      this.topPanel.add(this.alertIconLabel, this.cons);
      this.setConstraints(1, 1, 1, 1, 0.0, 0.0, 10, 2, LABEL_INSETS, 0, 0);
      this.topPanel.add(this.alertLabel, this.cons);
      this.setConstraints(1, 2, 2, 1, 0.1, 0.0, 10, 2, TEXT_INSETS, 0, 0);
      this.topPanel.add(this.alertDescription, this.cons);
      this.setConstraints(1, 3, 1, 1, 0.1, 0.0, 10, 2, TEXT_INSETS, 0, 0);
      this.topPanel.add(this.jSeparator, this.cons);
      this.setConstraints(1, 4, 1, 1, 0.1, 0.0, 10, 2, TEXT_INSETS, 0, 0);
      this.topPanel.add(this.advancedDescription, this.cons);
      this.buttonPanel.setLayout(new FlowLayout(2, 5, 5));
      this.buttonPanel.add(this.exitButton);
      this.buttonPanel.add(this.advancedButton);
      this.setConstraints(0, 5, 0, 1, 0.1, 0.0, 10, 2, TEXT_INSETS, 0, 0);
      this.topPanel.add(this.buttonPanel, this.cons);
   }

   void initActions(DevelopmentWarningPanel.Context context) {
      this.exitButton.addActionListener(new DevelopmentWarningPanel.ExitButtonAction(context));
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

   static enum Context {
      CERTIFICATE,
      PATCH;
   }

   static class ExitButtonAction implements ActionListener {
      private final DevelopmentWarningPanel.Context context;

      public ExitButtonAction(DevelopmentWarningPanel.Context context) {
         this.context = context;
      }

      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         try {
            UpdateManagerUtil.audit("Pressed Exit button - self signed " + this.context.name().toLowerCase(Locale.ENGLISH));
            UpdateManagerUtil.audit("Rejecting consent for Self Signed " + this.context.name().toLowerCase(Locale.ENGLISH));
         } catch (IOException var3) {
            DevelopmentWarningPanel.LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         }

         System.exit(1);
      }
   }
}
