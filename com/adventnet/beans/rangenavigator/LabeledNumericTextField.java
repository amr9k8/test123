package com.adventnet.beans.rangenavigator;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

public class LabeledNumericTextField extends JPanel {
   private JTextField tf = null;
   private JLabel jl = null;
   private GridBagLayout gl;
   private GridBagConstraints cons = null;
   private Insets inset = null;
   private int fieldSize = 3;

   public LabeledNumericTextField(String var1, int var2) {
      this.fieldSize = var2;
      this.gl = new GridBagLayout();
      this.setLayout(this.gl);
      this.cons = new GridBagConstraints();
      this.inset = new Insets(5, 5, 5, 5);
      this.setLabeledNumericTextFieldUI();
      this.setLabel(var1);
   }

   public LabeledNumericTextField(String var1, long var2, int var4) {
      this.fieldSize = var4;
      this.gl = new GridBagLayout();
      this.setLayout(this.gl);
      this.cons = new GridBagConstraints();
      this.inset = new Insets(0, 0, 0, 5);
      this.setLabeledNumericTextFieldUI();
      this.setLabel(var1);
      this.setNumber(var2);
   }

   private void setLabeledNumericTextFieldUI() {
      this.tf = new JTextField(this.fieldSize);
      this.tf.setMinimumSize(this.tf.getPreferredSize());
      this.tf.setDocument(new NumericTextField("0123456789"));
      this.tf.setHorizontalAlignment(4);
      this.jl = new JLabel();
      this.setConstraints(0, 0, 1, 1, 0.0, 1.0, 17, 0, this.inset, 0, 0);
      this.gl.setConstraints(this.jl, this.cons);
      this.add(this.jl);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 17, 0, this.inset, 0, 0);
      this.gl.setConstraints(this.tf, this.cons);
      this.add(this.tf);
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

   public void setLabel(String var1) {
      this.jl.setText(var1);
   }

   public String getLabel() {
      return this.jl.getText();
   }

   public void setNumber(long var1) {
      this.tf.setText(var1 + "");
      this.tf.setCaretPosition(0);
   }

   public long getNumber() {
      String var1 = this.tf.getText().trim();
      long var2 = 0L;
      if (!var1.equals("") && var1 != null) {
         var2 = Long.parseLong(this.tf.getText());
      }

      return var2;
   }

   public JTextField getField() {
      return this.tf;
   }

   public JLabel getLabelComponent() {
      return this.jl;
   }
}
