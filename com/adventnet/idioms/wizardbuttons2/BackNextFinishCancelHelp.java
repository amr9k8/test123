package com.adventnet.idioms.wizardbuttons2;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JRootPane;

public class BackNextFinishCancelHelp extends JPanel {
   private JButton backButton = null;
   private JButton nextButton = null;
   private JButton finishButton = null;
   private JButton cancelButton = null;
   private JButton helpButton = null;
   private JPanel buttonPanel = null;
   private static ResourceBundle bundle;
   private GridBagConstraints gridBagConstraints;
   private JButton[] jb = null;
   private String CMD_BACK = "cmd.back";
   private String CMD_NEXT = "cmd.next";
   private String CMD_FINISH = "cmd.finish";
   private String CMD_CANCEL = "cmd.cancel";
   private String CMD_HELP = "cmd.help";

   public BackNextFinishCancelHelp() {
      this.setButtonUI();
   }

   private void setButtonUI() {
      this.backButton = new JButton();
      this.nextButton = new JButton();
      this.finishButton = new JButton();
      this.cancelButton = new JButton();
      this.helpButton = new JButton();
      this.buttonPanel = new JPanel();
      this.backButton.setActionCommand(this.CMD_BACK);
      this.setBackLabel("< Back");
      this.nextButton.setActionCommand(this.CMD_NEXT);
      this.setNextLabel("Next >");
      this.finishButton.setActionCommand(this.CMD_FINISH);
      this.setFinishLabel("Finish");
      this.cancelButton.setActionCommand(this.CMD_CANCEL);
      this.setCancelLabel("Cancel");
      this.helpButton.setActionCommand(this.CMD_HELP);
      this.setHelpLabel("Help");
      this.layoutButtons();
      this.equalizeButtonSizes();
   }

   private void layoutButtons() {
      this.removeAll();
      this.setLayout(new GridBagLayout());
      this.gridBagConstraints = new GridBagConstraints();
      this.gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.gridBagConstraints.anchor = 17;
      this.add(this.backButton, this.gridBagConstraints);
      this.gridBagConstraints = new GridBagConstraints();
      this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
      this.gridBagConstraints.anchor = 17;
      this.add(this.nextButton, this.gridBagConstraints);
      this.gridBagConstraints = new GridBagConstraints();
      this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
      this.gridBagConstraints.anchor = 17;
      this.gridBagConstraints.weightx = 0.1;
      this.add(this.finishButton, this.gridBagConstraints);
      this.gridBagConstraints = new GridBagConstraints();
      this.gridBagConstraints.insets = new Insets(5, 17, 5, 5);
      this.gridBagConstraints.anchor = 13;
      this.gridBagConstraints.weightx = 0.1;
      this.add(this.cancelButton, this.gridBagConstraints);
      this.gridBagConstraints = new GridBagConstraints();
      this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
      this.gridBagConstraints.anchor = 13;
      this.add(this.helpButton, this.gridBagConstraints);
      this.equalizeButtonSizes();
   }

   public void setBackLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "< Back";
      }

      this.backButton.setText(getString(var1));
      this.backButton.setMnemonic(this.getBackLabel().charAt(2));
      this.equalizeButtonSizes();
   }

   public void setNextLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Next >";
      }

      this.nextButton.setText(getString(var1));
      this.nextButton.setMnemonic(this.getNextLabel().charAt(0));
      this.equalizeButtonSizes();
   }

   public void setFinishLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Finish";
      }

      this.finishButton.setText(getString(var1));
      this.equalizeButtonSizes();
   }

   public void setCancelLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Cancel";
      }

      this.cancelButton.setText(getString(var1));
      this.finishButton.setMnemonic(this.getFinishLabel().charAt(0));
      this.equalizeButtonSizes();
   }

   public void setHelpLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Help";
      }

      this.helpButton.setText(getString(var1));
      this.helpButton.setMnemonic(this.getHelpLabel().charAt(0));
      this.equalizeButtonSizes();
   }

   public String getBackLabel() {
      return this.backButton.getText();
   }

   public String getNextLabel() {
      return this.nextButton.getText();
   }

   public String getFinishLabel() {
      return this.finishButton.getText();
   }

   public String getCancelLabel() {
      return this.cancelButton.getText();
   }

   public String getHelpLabel() {
      return this.helpButton.getText();
   }

   public void addBackButtonListener(ActionListener var1) {
      this.backButton.addActionListener(var1);
   }

   public void addNextButtonListener(ActionListener var1) {
      this.nextButton.addActionListener(var1);
   }

   public void addFinishButtonListener(ActionListener var1) {
      this.finishButton.addActionListener(var1);
   }

   public void addCancelButtonListener(ActionListener var1) {
      this.cancelButton.addActionListener(var1);
   }

   public void addHelpButtonListener(ActionListener var1) {
      this.helpButton.addActionListener(var1);
   }

   public void removeBackButtonListener(ActionListener var1) {
      this.backButton.removeActionListener(var1);
   }

   public void removeNextButtonListener(ActionListener var1) {
      this.nextButton.removeActionListener(var1);
   }

   public void removeFinishButtonListener(ActionListener var1) {
      this.finishButton.removeActionListener(var1);
   }

   public void removeCancelButtonListener(ActionListener var1) {
      this.cancelButton.removeActionListener(var1);
   }

   public void removeHelpButtonListener(ActionListener var1) {
      this.helpButton.removeActionListener(var1);
   }

   private void equalizeButtonSizes() {
      JButton[] var1 = new JButton[]{this.backButton, this.nextButton, this.finishButton, this.cancelButton, this.helpButton};
      String[] var2 = new String[var1.length];

      for (int var3 = 0; var3 < var2.length; var3++) {
         var2[var3] = var1[var3].getText();
      }

      boolean var4 = false;
      Dimension var5 = new Dimension(0, 0);
      Object var6 = null;
      Object var7 = null;
      FontMetrics var8 = var1[0].getFontMetrics(var1[0].getFont());
      Graphics var9 = this.getGraphics();

      for (int var11 = 0; var11 < var2.length; var11++) {
         var6 = var8.getStringBounds(var2[var11], var9);
         var5.width = Math.max(var5.width, (int)var6.getWidth());
         var5.height = Math.max(var5.height, (int)var6.getHeight());
      }

      Insets var10 = var1[0].getBorder().getBorderInsets(var1[0]);
      var5.width = var5.width + var10.left + var10.right;
      var5.height = var5.height + var10.top + var10.bottom;

      for (int var12 = 0; var12 < var1.length; var12++) {
         var1[var12].setPreferredSize((Dimension)var5.clone());
         var1[var12].setMaximumSize((Dimension)var5.clone());
      }
   }

   public void setResourceBundle(ResourceBundle var1) {
      bundle = var1;
      this.setBackLabel(getString("< Back"));
      this.setNextLabel(getString("Next >"));
      this.setFinishLabel(getString("Finish"));
      this.setCancelLabel(getString("Cancel"));
      this.setHelpLabel(getString("Help"));
   }

   public ResourceBundle getResourceBundle() {
      return bundle;
   }

   public static String getString(String var0) {
      String var1 = null;
      if (bundle != null) {
         try {
            var1 = bundle.getString(var0);
         } catch (MissingResourceException var3) {
         }
      }

      return var1 != null && !var1.equals("") ? var1 : var0.trim();
   }

   public void setDefaultButtonAsNext(JRootPane var1) {
      var1.setDefaultButton(this.nextButton);
   }

   public void setDefaultButtonAsFinish(JRootPane var1) {
      var1.setDefaultButton(this.finishButton);
   }

   public void backButtonEnabled(boolean var1) {
      if (var1) {
         this.backButton.setEnabled(true);
      } else {
         this.backButton.setEnabled(false);
      }
   }

   public void nextButtonEnabled(boolean var1) {
      if (var1) {
         this.nextButton.setEnabled(true);
      } else {
         this.nextButton.setEnabled(false);
      }
   }

   public void finishButtonEnabled(boolean var1) {
      if (var1) {
         this.finishButton.setEnabled(true);
      } else {
         this.finishButton.setEnabled(false);
      }
   }

   public JButton[] getButtonArray() {
      this.jb = new JButton[5];
      this.jb[0] = this.backButton;
      this.jb[1] = this.nextButton;
      this.jb[2] = this.finishButton;
      this.jb[3] = this.cancelButton;
      this.jb[4] = this.helpButton;
      return this.jb;
   }
}
