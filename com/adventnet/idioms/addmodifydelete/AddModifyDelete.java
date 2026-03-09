package com.adventnet.idioms.addmodifydelete;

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

public class AddModifyDelete extends JPanel {
   private int state;
   public static int HORIZONTAL = 0;
   public static int VERTICAL = 1;
   private JButton[] jb;
   private JPanel buttonPanel;
   private JButton addButton;
   private JButton modifyButton;
   private JButton deleteButton;
   private static ResourceBundle bundle;
   private GridBagConstraints gridBagConstraints;
   private String CMD_ADD;
   private String CMD_MODIFY;
   private String CMD_DELETE;

   public AddModifyDelete() {
      this.state = HORIZONTAL;
      this.jb = null;
      this.buttonPanel = null;
      this.addButton = null;
      this.modifyButton = null;
      this.deleteButton = null;
      this.CMD_ADD = "cmd.add";
      this.CMD_MODIFY = "cmd.modify";
      this.CMD_DELETE = "cmd.delete";
      this.setButtonUI();
   }

   private void setButtonUI() {
      this.addButton = new JButton();
      this.modifyButton = new JButton();
      this.deleteButton = new JButton();
      this.addButton.setActionCommand(this.CMD_ADD);
      this.setAddLabel("Add");
      this.modifyButton.setActionCommand(this.CMD_MODIFY);
      this.setModifyLabel("Modify");
      this.deleteButton.setActionCommand(this.CMD_DELETE);
      this.setDeleteLabel("Delete");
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
         this.add(this.addButton, this.gridBagConstraints);
         this.gridBagConstraints = new GridBagConstraints();
         this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
         this.gridBagConstraints.anchor = 13;
         this.add(this.modifyButton, this.gridBagConstraints);
         this.gridBagConstraints = new GridBagConstraints();
         this.gridBagConstraints.insets = new Insets(5, 0, 5, 5);
         this.gridBagConstraints.anchor = 13;
         this.add(this.deleteButton, this.gridBagConstraints);
         this.equalizeButtonSizes();
      }

      if (this.getOrientation() == 1) {
         this.removeAll();
         this.setLayout(new BoxLayout(this, 1));
         this.add(this.addButton);
         this.add(Box.createRigidArea(new Dimension(0, 5)));
         this.add(this.modifyButton);
         this.add(Box.createRigidArea(new Dimension(0, 5)));
         this.add(this.deleteButton);
         this.equalizeButtonSizes();
      }
   }

   public void setAddLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Add";
      }

      this.addButton.setText(getString(var1));
      this.addButton.setMnemonic(this.getAddLabel().charAt(0));
      this.equalizeButtonSizes();
   }

   public void setModifyLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Modify";
      }

      this.modifyButton.setText(getString(var1));
      this.modifyButton.setMnemonic(this.getModifyLabel().charAt(0));
      this.equalizeButtonSizes();
   }

   public void setDeleteLabel(String var1) {
      if (var1.trim().equals("") || var1 == null) {
         var1 = "Delete";
      }

      this.deleteButton.setText(getString(var1));
      this.deleteButton.setMnemonic(this.getDeleteLabel().charAt(0));
      this.equalizeButtonSizes();
   }

   public String getAddLabel() {
      return this.addButton.getText();
   }

   public String getModifyLabel() {
      return this.modifyButton.getText();
   }

   public String getDeleteLabel() {
      return this.deleteButton.getText();
   }

   public void setOrientation(int var1) {
      this.state = var1;
      this.layoutButtons();
   }

   public int getOrientation() {
      return this.state;
   }

   public void addAddButtonListener(ActionListener var1) {
      this.addButton.addActionListener(var1);
   }

   public void addModifyButtonListener(ActionListener var1) {
      this.modifyButton.addActionListener(var1);
   }

   public void addDeleteButtonListener(ActionListener var1) {
      this.deleteButton.addActionListener(var1);
   }

   public void removeAddButtonListener(ActionListener var1) {
      this.addButton.removeActionListener(var1);
   }

   public void removeModifyButtonListener(ActionListener var1) {
      this.modifyButton.removeActionListener(var1);
   }

   public void removeDeleteButtonListener(ActionListener var1) {
      this.deleteButton.removeActionListener(var1);
   }

   private void equalizeButtonSizes() {
      JButton[] var1 = new JButton[]{this.addButton, this.modifyButton, this.deleteButton};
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
      this.setAddLabel(getString("Add"));
      this.setModifyLabel(getString("Modify"));
      this.setDeleteLabel(getString("Delete"));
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

   public void addButtonEnabled(boolean var1) {
      if (var1) {
         this.addButton.setEnabled(true);
      } else {
         this.addButton.setEnabled(false);
      }
   }

   public void modifyButtonEnabled(boolean var1) {
      if (var1) {
         this.modifyButton.setEnabled(true);
      } else {
         this.modifyButton.setEnabled(false);
      }
   }

   public void deleteButtonEnabled(boolean var1) {
      if (var1) {
         this.deleteButton.setEnabled(true);
      } else {
         this.deleteButton.setEnabled(false);
      }
   }

   public JButton[] getButtonArray() {
      this.jb = new JButton[3];
      this.jb[0] = this.addButton;
      this.jb[1] = this.modifyButton;
      this.jb[2] = this.deleteButton;
      return this.jb;
   }
}
