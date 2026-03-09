package com.adventnet.beans.rangenavigator;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JPanel;

public class RangePanel extends JPanel {
   private LabeledNumericTextField first;
   private LabeledNumericTextField second;
   private GridBagLayout gl;
   private GridBagConstraints cons;
   private Insets inset;

   public RangePanel(String var1, long var2, String var4, long var5, int var7, int var8) {
      this.first = new LabeledNumericTextField(var1, var2, var7);
      this.second = new LabeledNumericTextField(var4, var5, var8);
      this.setRangePanelUI();
   }

   private void setRangePanelUI() {
      this.gl = new GridBagLayout();
      this.setLayout(this.gl);
      this.cons = new GridBagConstraints();
      this.inset = new Insets(0, 5, 0, 5);
      this.setConstraints(0, 0, 1, 1, 0.0, 1.0, 17, 0, this.inset, 0, 0);
      this.gl.setConstraints(this.first, this.cons);
      this.add(this.first);
      this.inset = new Insets(0, 0, 0, 5);
      this.setConstraints(1, 0, 1, 1, 0.1, 1.0, 17, 0, this.inset, 0, 0);
      this.gl.setConstraints(this.second, this.cons);
      this.add(this.second);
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

   public LabeledNumericTextField getFirstComponent() {
      return this.first;
   }

   public LabeledNumericTextField getSecondComponent() {
      return this.second;
   }

   public void setFirstText(String var1) {
      this.first.setLabel(var1);
   }

   public void setSecondText(String var1) {
      this.second.setLabel(var1);
   }

   public String getFirstText() {
      return this.first.getLabel();
   }

   public String getSecondText() {
      return this.second.getLabel();
   }

   public void setFirstValue(int var1) {
      this.first.setNumber(var1);
   }

   public void setSecondValue(int var1) {
      this.second.setNumber(var1);
   }
}
