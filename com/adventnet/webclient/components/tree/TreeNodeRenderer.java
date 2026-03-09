package com.adventnet.webclient.components.tree;

import com.adventnet.webclient.ClientException;
import java.util.Properties;
import javax.swing.tree.TreeNode;

public interface TreeNodeRenderer {
   void setTreeNode(TreeNode var1) throws ClientException;

   String getDisplayName();

   String getActionLink();

   String getTarget();

   String getImageIcon();

   String getID();

   Properties getNodeProperties();
}
