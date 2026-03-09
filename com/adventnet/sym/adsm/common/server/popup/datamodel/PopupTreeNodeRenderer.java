package com.adventnet.sym.adsm.common.server.popup.datamodel;

import com.adventnet.sym.adsm.common.server.model.DirectoryObjectTreeNode;
import com.adventnet.sym.adsm.common.server.model.TreeObject;
import com.adventnet.webclient.ClientException;
import com.adventnet.webclient.components.tree.TreeNodeRenderer;
import java.util.Properties;
import javax.swing.tree.TreeNode;

public class PopupTreeNodeRenderer implements TreeNodeRenderer {
   private String actionLink = null;
   private String displayName = null;
   private String id = null;
   private String imageIcon = null;
   private String target = null;

   public String getActionLink() {
      return this.actionLink;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public String getID() {
      return this.id;
   }

   public String getImageIcon() {
      return this.imageIcon;
   }

   public String getTarget() {
      return this.target;
   }

   public void setTreeNode(TreeNode treeNode) throws ClientException {
      DirectoryObjectTreeNode node = (DirectoryObjectTreeNode)treeNode;
      TreeObject object = (TreeObject)node.getUserObject();
      if (object.getGuid() == null) {
         this.id = "All";
      } else {
         this.id = object.getGuid();
      }

      this.actionLink = object.getActionLink();
      this.displayName = object.getName();
      this.imageIcon = object.getImageIcon();
      this.target = "center";
   }

   public Properties getNodeProperties() {
      return null;
   }
}
