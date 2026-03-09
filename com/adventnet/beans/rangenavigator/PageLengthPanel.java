package com.adventnet.beans.rangenavigator;

import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.EventListener;
import java.util.Vector;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

public class PageLengthPanel extends JPanel implements ActionListener {
   private JPanel pageLengthPanel = null;
   private JLabel showLabel = null;
   private JComboBox pageLength = null;
   private JTextField pageLengthTextfield = null;
   private JLabel perPageLabel = null;
   private GridBagConstraints cons = null;
   private Insets inset = null;
   private GridBagLayout gl;
   // $VF: synthetic field
   static Class class$java$awt$event$ActionListener;

   public PageLengthPanel() {
      this.showLabel = new JLabel("Show");
      this.pageLength = new JComboBox();
      this.pageLength.setMaximumRowCount(5);
      this.pageLength.setPreferredSize(new Dimension(60, this.pageLength.getPreferredSize().height));
      this.pageLength.setMinimumSize(this.pageLength.getPreferredSize());
      this.pageLengthTextfield = (JTextField)this.pageLength.getEditor().getEditorComponent();
      this.pageLengthTextfield.setDocument(new NumericTextField("0123456789"));
      this.pageLengthTextfield.setHorizontalAlignment(4);
      this.perPageLabel = new JLabel("per page");
      this.setPageLengthUI();
   }

   public void setPageLengthUI() {
      this.gl = new GridBagLayout();
      this.setLayout(this.gl);
      this.cons = new GridBagConstraints();
      this.inset = new Insets(0, 5, 0, 0);
      this.pageLength.addActionListener(this);
      this.setConstraints(0, 0, 1, 1, 0.0, 1.0, 10, 0, this.inset, 0, 0);
      this.gl.setConstraints(this.showLabel, this.cons);
      this.add(this.showLabel);
      this.setConstraints(1, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
      this.gl.setConstraints(this.pageLength, this.cons);
      this.add(this.pageLength);
      this.setConstraints(2, 0, 1, 1, 0.1, 0.0, 17, 0, this.inset, 0, 0);
      this.gl.setConstraints(this.perPageLabel, this.cons);
      this.add(this.perPageLabel);
   }

   private void setConstraints(int var1, int var2, int var3, int var4, double var5, double var7, int var9, int var10, Insets var11, int var12, int var13) {
      this.cons.gridx = var1;
      this.cons.gridy = var2;
      this.cons.gridwidth = var3;
      this.cons.gridheight = var4;
      this.cons.weightx = var5;
      this.cons.weighty = var7;
      this.cons.anchor = var9;
      this.cons.fill = var10;
      this.cons.insets = var11;
      this.cons.ipadx = var12;
      this.cons.ipady = var13;
   }

   public void setPageLengthText(String var1) {
      this.showLabel.setText(var1);
   }

   public String getPageLengthText() {
      return this.showLabel.getText();
   }

   public void setPerPageText(String var1) {
      this.perPageLabel.setText(var1);
   }

   public String getPerPageText() {
      return this.perPageLabel.getText();
   }

   public void setNumber(int var1) {
      this.pageLengthTextfield.setText(var1 + "");
   }

   public String getNumber() {
      String var1 = "";
      if (this.getPageLengthCombo().isEditable()) {
         var1 = this.pageLengthTextfield.getText().trim();
      } else {
         var1 = this.getPageLengthCombo().getSelectedItem().toString();
      }

      return var1;
   }

   JComboBox getPageLengthCombo() {
      return this.pageLength;
   }

   public void setPageLength(int[] var1) {
      var1 = this.putDefaultValues(var1);
      var1 = this.SelectionSort(var1);
      if (var1.length != 0) {
         EventListener[] var2 = this.pageLength
            .getListeners(
               class$java$awt$event$ActionListener == null
                  ? (class$java$awt$event$ActionListener = class$("java.awt.event.ActionListener"))
                  : class$java$awt$event$ActionListener
            );

         for (int var3 = 0; var3 < var2.length; var3++) {
            this.pageLength.removeActionListener((ActionListener)var2[var3]);
         }

         this.pageLength.removeAllItems();

         for (int var4 = 0; var4 < var1.length; var4++) {
            if (var1[var4] != 0) {
               this.pageLength.addItem(new Integer(var1[var4]) + "");
            }
         }

         for (int var5 = 0; var5 < var2.length; var5++) {
            this.pageLength.addActionListener((ActionListener)var2[var5]);
         }
      }
   }

   public int[] getPageLengthComboItems() {
      int var1 = this.getPageLengthCombo().getItemCount();
      int[] var2 = new int[var1];

      for (int var3 = 0; var3 < var1; var3++) {
         var2[var3] = Integer.parseInt(this.getPageLengthCombo().getItemAt(var3).toString().trim());
      }

      return var2;
   }

   private int[] putDefaultValues(int[] var1) {
      int[] var2 = new int[]{10, 15, 25, 50, 100};
      if (var1.length == 0) {
         var1 = var2;
      } else {
         int var3 = 0;

         for (int var4 = 0; var4 < var1.length; var4++) {
            if (var1[var4] != 0) {
               var3++;
            }
         }

         if (var3 == 0) {
            var1 = var2;
         }
      }

      return var1;
   }

   private int[] removeDuplicates(int[] var1) {
      Vector var2 = new Vector();

      for (int var3 = 0; var3 < var1.length; var3++) {
         if (!var2.contains(new Integer(var1[var3]))) {
            var2.add(new Integer(var1[var3]));
         }
      }

      Object[] var4 = var2.toArray();
      int[] var5 = new int[var4.length];

      for (int var6 = 0; var6 < var4.length; var6++) {
         var5[var6] = (Integer)var4[var6];
      }

      return var5;
   }

   public int[] SelectionSort(int[] var1) {
      int var2 = 0;

      for (int var3 = 0; var3 < var1.length; var3++) {
         var2 = var3;

         for (int var4 = var3 + 1; var4 < var1.length; var4++) {
            if (var1[var4] < var1[var2]) {
               var2 = var4;
            }
         }

         int var5 = var1[var3];
         var1[var3] = var1[var2];
         var1[var2] = var5;
      }

      return this.removeDuplicates(var1);
   }

   public void actionPerformed(ActionEvent var1) {
   }

   public JLabel getShowLabel() {
      return this.showLabel;
   }

   public JLabel getPerpageLabel() {
      return this.perPageLabel;
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
