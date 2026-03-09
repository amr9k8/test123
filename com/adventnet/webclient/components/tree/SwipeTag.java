package com.adventnet.webclient.components.tree;

import com.adventnet.webclient.ClientException;
import java.util.ArrayList;
import java.util.logging.Logger;
import javax.servlet.jsp.JspTagException;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeNode;

public class SwipeTag extends BaseTreeTag {
   Logger logger = Logger.getLogger(this.getClass().getName());

   protected void setOpenedNodes() {
      String requestedNode = this.getStateParameter("nodeClicked");
      String firstChild = this.getCurrentStateParameter("firstChild");
      String nVar = this.getKey() + "_PREVIOUS_NODE";
      if (requestedNode != null) {
         if (firstChild != null) {
            String previousOpenedNode = (String)this.session.getAttribute(nVar);
            if (previousOpenedNode != null) {
               if (previousOpenedNode.equals(requestedNode)) {
                  this.openedNodes.remove(requestedNode);
                  this.session.removeAttribute(nVar);
               } else {
                  this.openedNodes.remove(previousOpenedNode);
                  this.openedNodes.add(requestedNode);
                  this.session.setAttribute(nVar, requestedNode);
               }
            } else {
               this.openedNodes.add(requestedNode);
               this.session.setAttribute(nVar, requestedNode);
            }
         }
      } else if (this.openedNodes.contains(requestedNode)) {
         this.openedNodes.remove(requestedNode);
      } else {
         this.openedNodes.add(requestedNode);
      }

      if (this.uniqueId == null) {
         this.session.setAttribute("PREVIOUS_VAR", nVar);
      }
   }

   protected void iterateChildren(TreeNode treeNode, String img1, int level) throws JspTagException {
      TreeNodeRenderer nodeRenderer = this.getRendererImpl();

      try {
         nodeRenderer.setTreeNode(treeNode);
      } catch (ClientException var16) {
         throw new JspTagException(var16.getMessage());
      }

      String nodeID = nodeRenderer.getID();
      this.levels.put(nodeID, new Integer(level).toString());
      this.nodes.add(nodeRenderer);
      if (this.openedNodes.contains(nodeID)) {
         ArrayList imageVector = this.setImageVector(treeNode.getParent(), img1);
         this.treeImages.add(imageVector);
         int childCount = treeNode.getChildCount();

         for (int i = 0; i < childCount; i++) {
            TreeNode childNode = treeNode.getChildAt(i);
            TreeNodeRenderer childRenderer = this.getRendererImpl();

            try {
               childRenderer.setTreeNode(childNode);
            } catch (ClientException var15) {
               throw new JspTagException(var15.getMessage());
            }

            this.nodes.add(childRenderer);
            String childID = childRenderer.getID();
            this.levels.put(childID, new Integer(level + 1).toString());
            ArrayList cVector = null;
            String img = null;
            if (!childNode.isLeaf()) {
               if (this.openedNodes.contains(childID)) {
                  img = TreeImageConstants.LAST_NODE_OPENED_IMAGE;
                  DefaultTreeModel simpleTreeModel = new DefaultTreeModel(childNode);
                  this.pageContext.setAttribute("tree", simpleTreeModel);
               } else {
                  img = TreeImageConstants.LAST_NODE_CLOSED_IMAGE;
               }
            } else {
               if (this.openedNodes.contains(childID) && this.uniqueId == null) {
                  DefaultTreeModel simpleTreeModel = new DefaultTreeModel(childNode);
                  this.pageContext.setAttribute("tree", simpleTreeModel);
               }

               img = TreeImageConstants.SPACE_IMAGE;
            }

            cVector = this.setImageVector(childNode.getParent(), img);
            this.treeImages.add(cVector);
         }
      } else {
         TreeNode parentNode = treeNode.getParent();
         if (parentNode != null) {
            int childs = parentNode.getChildCount();
            ArrayList imageVector = null;
            imageVector = this.setImageVector(treeNode.getParent(), TreeImageConstants.LAST_NODE_CLOSED_IMAGE);
            this.treeImages.add(imageVector);
         }
      }
   }

   public void release() {
      super.release();
      if (this.uniqueId != null) {
         this.session.removeAttribute(this.uniqueId + "_nodeClicked");
         this.session.removeAttribute(this.uniqueId + "_firstChild");
      }
   }
}
