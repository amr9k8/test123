package com.adventnet.beans.xtable;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JLabel;
import javax.swing.JPanel;

class HeaderPanel extends JPanel {
   JLabel modelSort;
   JLabel header;
   JLabel viewSort;

   public HeaderPanel() {
      this.initComponents();
   }

   private void initComponents() {
      this.header = new JLabel();
      this.modelSort = new JLabel();
      this.viewSort = new JLabel();
      this.setLayout(new GridBagLayout());
      GridBagConstraints var1 = new GridBagConstraints();
      var1.fill = 2;
      var1.anchor = 17;
      var1.weightx = 0.1;
      this.add(this.header, var1);
      this.modelSort.setIconTextGap(0);
      var1 = new GridBagConstraints();
      var1.anchor = 13;
      this.add(this.modelSort, var1);
      this.viewSort.setIconTextGap(0);
      var1 = new GridBagConstraints();
      var1.anchor = 13;
      var1.insets = new Insets(0, 2, 0, 0);
      this.add(this.viewSort, var1);
   }
}
