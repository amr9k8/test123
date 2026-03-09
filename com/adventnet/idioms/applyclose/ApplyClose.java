package com.adventnet.idioms.applyclose;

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

public class ApplyClose extends JPanel {
   private int state;
   public static int HORIZONTAL = 0;
   public static int VERTICAL = 1;
   private JButton[] jb;
   private JPanel buttonPanel;
   private JButton applyButton;
   private JButton closeButton;
   private static ResourceBundle bundle;
   private GridBagConstraints gridBagConstraints;
   private String CMD_APPLY;
   private String CMD_CLOSE;

   public ApplyClose() {
      this.state = HORIZONTAL;
      this.jb = null;
      this.buttonPanel = null;
      this.applyButton = null;
      this.closeButton = null;
      this.CMD_APPLY = "cmd.apply";
      this.CMD_CLOSE = "cmd.close";
      this.setButtonUI();
   }

   private void setButtonUI() {
      this.applyButton = new JButton();
      this.closeButton = new JButton();
      this.applyButton.setActionCommand(this.CMD_APPLY);
      this.setApplyLabel("Apply");
      this.closeButton.setActionCommand(this.CMD_CLOSE);
      this.setCloseLabel("Close");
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
         this.add(this.applyButton, this.gridBagConstraints);
         this.gridBagConstraints = new GridBagConstraints();
         this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
         this.gridBagConstraints.anchor = 13;
         this.add(this.closeButton, this.gridBagConstraints);
         this.equalizeButtonSizes();
      }

      if (this.getOrientation() == 1) {
         this.removeAll();
         this.setLayout(new BoxLayout(this, 1));
         this.add(this.applyButton);
         this.add(Box.createRigidArea(new Dimension(0, 5)));
         this.add(this.closeButton);
         this.equalizeButtonSizes();
      }
   }

   public void setApplyLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Apply";
      }

      this.applyButton.setText(getString(var1));
      this.equalizeButtonSizes();
   }

   public void setCloseLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Close";
      }

      this.closeButton.setText(getString(var1));
      this.closeButton.setMnemonic(this.getCloseLabel().charAt(0));
      this.equalizeButtonSizes();
   }

   public String getApplyLabel() {
      return this.applyButton.getText();
   }

   public String getCloseLabel() {
      return this.closeButton.getText();
   }

   public void setOrientation(int var1) {
      this.state = var1;
      this.layoutButtons();
   }

   public int getOrientation() {
      return this.state;
   }

   public void addApplyButtonListener(ActionListener var1) {
      this.applyButton.addActionListener(var1);
   }

   public void addCloseButtonListener(ActionListener var1) {
      this.closeButton.addActionListener(var1);
   }

   public void removeApplyButtonListener(ActionListener var1) {
      this.applyButton.removeActionListener(var1);
   }

   public void removeCloseButtonListener(ActionListener var1) {
      this.closeButton.removeActionListener(var1);
   }

   private void equalizeButtonSizes() {
      JButton[] var1 = new JButton[]{this.applyButton, this.closeButton};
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
      this.setApplyLabel(getString("Apply"));
      this.setCloseLabel(getString("Close"));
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
      var1.setDefaultButton(this.applyButton);
   }

   public void applyButtonEnabled(boolean var1) {
      if (var1) {
         this.applyButton.setEnabled(true);
      } else {
         this.applyButton.setEnabled(false);
      }
   }

   public JButton[] getButtonArray() {
      this.jb = new JButton[2];
      this.jb[0] = this.applyButton;
      this.jb[1] = this.closeButton;
      return this.jb;
   }
}
