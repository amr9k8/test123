package com.adventnet.idioms.okcancelapplyhelp;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JRootPane;

public class OkCancelApplyHelp extends JPanel {
   private int state;
   public static int HORIZONTAL = 0;
   public static int VERTICAL = 1;
   private JButton[] jb;
   private JPanel buttonPanel;
   private JButton okButton;
   private JButton cancelButton;
   private JButton applyButton;
   private JButton helpButton;
   private static ResourceBundle bundle;
   private GridBagConstraints gridBagConstraints;
   private String CMD_CANCEL;
   private String CMD_HELP;
   private String CMD_OK;
   private String CMD_APPLY;

   public OkCancelApplyHelp() {
      this.state = HORIZONTAL;
      this.jb = null;
      this.buttonPanel = null;
      this.okButton = null;
      this.cancelButton = null;
      this.applyButton = null;
      this.helpButton = null;
      this.CMD_CANCEL = "cmd.cancel";
      this.CMD_HELP = "cmd.help";
      this.CMD_OK = "cmd.ok";
      this.CMD_APPLY = "cmd.apply";
      this.setButtonUI();
   }

   private void setButtonUI() {
      this.okButton = new JButton();
      this.cancelButton = new JButton();
      this.applyButton = new JButton();
      this.helpButton = new JButton();
      this.okButton.setActionCommand(this.CMD_OK);
      this.setOKLabel("OK");
      this.cancelButton.setActionCommand(this.CMD_CANCEL);
      this.setCancelLabel("Cancel");
      this.applyButton.setActionCommand(this.CMD_APPLY);
      this.setApplyLabel("Apply");
      this.helpButton.setActionCommand(this.CMD_HELP);
      this.setHelpLabel("Help");
      this.setOrientation(0);
      this.layoutButtons();
      this.equalizeButtonSizes();
   }

   private void layoutButtons() {
      if (this.getOrientation() == 0) {
         this.removeAll();
         this.setLayout(new GridBagLayout());
         this.gridBagConstraints = new GridBagConstraints();
         this.gridBagConstraints.insets = new Insets(5, 5, 5, 5);
         this.gridBagConstraints.anchor = 13;
         this.gridBagConstraints.weightx = 0.1;
         this.add(this.okButton, this.gridBagConstraints);
         this.gridBagConstraints = new GridBagConstraints();
         this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
         this.gridBagConstraints.anchor = 13;
         this.add(this.cancelButton, this.gridBagConstraints);
         this.gridBagConstraints = new GridBagConstraints();
         this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
         this.gridBagConstraints.anchor = 13;
         this.add(this.applyButton, this.gridBagConstraints);
         this.gridBagConstraints = new GridBagConstraints();
         this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
         this.gridBagConstraints.anchor = 13;
         this.add(this.helpButton, this.gridBagConstraints);
         this.equalizeButtonSizes();
      }

      if (this.getOrientation() == 1) {
         this.removeAll();
         this.setLayout(new BoxLayout(this, 1));
         this.add(this.okButton);
         this.add(Box.createRigidArea(new Dimension(0, 5)));
         this.add(this.cancelButton);
         this.add(Box.createRigidArea(new Dimension(0, 5)));
         this.add(this.applyButton);
         this.add(Box.createRigidArea(new Dimension(0, 5)));
         this.add(this.helpButton);
         this.equalizeButtonSizes();
      }
   }

   public void setOKLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "OK";
      }

      this.okButton.setText(getString(var1));
      this.equalizeButtonSizes();
   }

   public void setCancelLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Cancel";
      }

      this.cancelButton.setText(getString(var1));
      this.equalizeButtonSizes();
   }

   public void setApplyLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Apply";
      }

      this.applyButton.setText(getString(var1));
      this.applyButton.setMnemonic(this.getApplyLabel().charAt(0));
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

   public String getOKLabel() {
      return this.okButton.getText();
   }

   public String getCancelLabel() {
      return this.cancelButton.getText();
   }

   public String getApplyLabel() {
      return this.applyButton.getText();
   }

   public String getHelpLabel() {
      return this.helpButton.getText();
   }

   public void setOrientation(int var1) {
      this.state = var1;
      this.layoutButtons();
   }

   public int getOrientation() {
      return this.state;
   }

   public void addOKButtonListener(ActionListener var1) {
      this.okButton.addActionListener(var1);
   }

   public void addCancelButtonListener(ActionListener var1) {
      this.cancelButton.addActionListener(var1);
   }

   public void addApplyButtonListener(ActionListener var1) {
      this.applyButton.addActionListener(var1);
   }

   public void addHelpButtonListener(ActionListener var1) {
      this.helpButton.addActionListener(var1);
   }

   public void removeOKButtonListener(ActionListener var1) {
      this.okButton.removeActionListener(var1);
   }

   public void removeCancelButtonListener(ActionListener var1) {
      this.cancelButton.removeActionListener(var1);
   }

   public void removeApplyButtonListener(ActionListener var1) {
      this.applyButton.removeActionListener(var1);
   }

   public void removeHelpButtonListener(ActionListener var1) {
      this.helpButton.removeActionListener(var1);
   }

   private void equalizeButtonSizes() {
      JButton[] var1 = new JButton[]{this.okButton, this.cancelButton, this.applyButton, this.helpButton};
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
      this.setOKLabel(getString("OK"));
      this.setCancelLabel(getString("Cancel"));
      this.setApplyLabel(getString("Apply"));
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

   public void setDefaultButton(JRootPane var1) {
      var1.setDefaultButton(this.okButton);
   }

   public void okButtonEnabled(boolean var1) {
      if (var1) {
         this.okButton.setEnabled(true);
      } else {
         this.okButton.setEnabled(false);
      }
   }

   public void applyButtonEnabled(boolean var1) {
      if (var1) {
         this.applyButton.setEnabled(true);
      } else {
         this.applyButton.setEnabled(false);
      }
   }

   public JButton[] getButtonArray() {
      this.jb = new JButton[4];
      this.jb[0] = this.okButton;
      this.jb[1] = this.cancelButton;
      this.jb[2] = this.applyButton;
      this.jb[3] = this.helpButton;
      return this.jb;
   }
}
