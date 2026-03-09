package com.adventnet.tools.update.installer;

import java.awt.Color;
import java.awt.Component;
import javax.swing.JLabel;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;

public class VersionTreeRenderer extends DefaultTreeCellRenderer {
   private JLabel theLabel = new JLabel();

   public VersionTreeRenderer() {
      this.theLabel.setOpaque(true);
   }

   @Override
   public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded, boolean leaf, int row, boolean hasFocus) {
      DefaultMutableTreeNode node = (DefaultMutableTreeNode)value;
      Object userObject = node.getUserObject();
      if (userObject instanceof String) {
         String treeName = (String)userObject;
         this.theLabel.setText(treeName);
         if (node.isRoot()) {
            this.theLabel.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/service_pack.png", null, true));
         } else if (node.getRoot().getIndex(node) == 0) {
            this.theLabel.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/trash2.png", null, true));
         } else {
            this.theLabel.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/trash1.png", null, true));
         }
      }

      if (selected) {
         this.theLabel.setBackground(Color.blue);
         this.theLabel.setForeground(Color.white);
      } else {
         this.theLabel.setBackground(tree.getBackground());
         this.theLabel.setForeground(tree.getForeground());
      }

      return this.theLabel;
   }
}
