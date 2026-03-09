package com.adventnet.beans.rangenavigator;

import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Vector;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

public class ActionComboPanel extends JPanel {
   private JComboBox actionCombo;
   private JLabel actionLabel;

   public ActionComboPanel() {
      this.initComponents();
   }

   private void initComponents() {
      this.actionLabel = new JLabel();
      this.actionCombo = new JComboBox();
      this.setLayout(new GridBagLayout());
      this.actionLabel.setText("Actions");
      GridBagConstraints var1 = new GridBagConstraints();
      var1.insets = new Insets(0, 5, 0, 0);
      var1.anchor = 17;
      var1.weighty = 0.1;
      this.add(this.actionLabel, var1);
      var1 = new GridBagConstraints();
      var1.fill = 2;
      var1.insets = new Insets(0, 5, 0, 5);
      var1.anchor = 17;
      var1.weightx = 0.1;
      this.add(this.actionCombo, var1);
   }

   public String getActionLabel() {
      return this.actionLabel.getText();
   }

   public JLabel getActionLabelComponent() {
      return this.actionLabel;
   }

   public void setActionLabel(String var1) {
      this.actionLabel.setText(var1);
   }

   JComboBox getActionCombo() {
      return this.actionCombo;
   }

   public void addActionComboButtonItems(JToggleButton var1) {
      ComboBoxRenderer var2 = new ComboBoxRenderer();
      var2.setPreferredSize(new Dimension(30, 30));
      this.actionCombo.setRenderer(var2);
      this.actionCombo.setMaximumRowCount(8);
      if (var1 != null) {
         this.actionCombo.addItem(var1);
      }
   }

   public void addActionComboStringItems(String[] var1) {
      if (var1 != null) {
         DefaultListCellRenderer var2 = new DefaultListCellRenderer();
         this.actionCombo.setRenderer(var2);
         this.actionCombo.setMaximumRowCount(3);

         for (int var3 = 0; var3 < var1.length; var3++) {
            if (var1[var3] == null) {
               var1[var3] = "";
            }
         }

         var1 = this.removeDuplicates(var1);

         for (int var4 = 0; var4 < var1.length; var4++) {
            this.actionCombo.addItem(var1[var4]);
         }
      }
   }

   private String[] removeDuplicates(String[] var1) {
      Vector var2 = new Vector();

      for (int var3 = 0; var3 < var1.length; var3++) {
         if (!var2.contains(var1[var3].trim())) {
            var2.add(var1[var3]);
         }
      }

      Object[] var4 = var2.toArray();
      String[] var5 = new String[var4.length];

      for (int var6 = 0; var6 < var4.length; var6++) {
         var5[var6] = var4[var6].toString();
      }

      return var5;
   }
}
