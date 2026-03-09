package com.adventnet.webclient.components.tree;

import com.adventnet.webclient.ClientException;
import com.adventnet.webclient.components.BaseTagSupport;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.servlet.jsp.JspTagException;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreeNode;

public abstract class BaseTreeTag extends BaseTagSupport {
   public TreeNode rootNode = null;
   public ArrayList nodes = null;
   public ArrayList treeImages = null;
   public int totalCount = 0;
   public int currentCount = 0;
   public ArrayList openedNodes = null;
   protected HttpSession session = null;
   protected Hashtable levels = null;
   protected String rendererClass = null;
   protected boolean showLines = true;
   protected HttpServletRequest request = null;
   private Properties nodeProps = null;
   public boolean showRootNode = true;
   private String nodeToOpen = null;
   private boolean openFirstChild = false;
   private StringBuffer nodeVar = null;
   protected String uniqueId;

   public void setShowLines(boolean showLines) {
      this.showLines = showLines;
   }

   public void setTreeNodeRenderer(String treeNodeRenderer) {
      this.rendererClass = treeNodeRenderer;
   }

   public void setShowRootNode(boolean showRootNode) {
      this.showRootNode = showRootNode;
   }

   public void setOpenFirstChild(boolean openFirstChild) {
      this.openFirstChild = openFirstChild;
   }

   public void setNodeToOpen(String nodeToOpen) {
      this.nodeToOpen = nodeToOpen;
   }

   public int doStartTag() throws JspTagException {
      super.doStartTag();
      this.setNodeVar();
      this.currentCount = 0;
      TreeModel treeModel = (TreeModel)this.getDataModel();
      if (treeModel == null) {
         throw new JspTagException("TreeModel retrieved is null ");
      } else {
         if (!this.showRootNode) {
            this.currentCount = 1;
         }

         this.nodes = new ArrayList();
         this.treeImages = new ArrayList();
         this.levels = new Hashtable();
         this.session = this.pageContext.getSession();
         this.request = (HttpServletRequest)this.pageContext.getRequest();
         String nVar = this.getKey() + "_OPENED-NODES";
         this.openedNodes = (ArrayList)this.session.getAttribute(nVar);
         if (this.openedNodes == null) {
            this.openedNodes = new ArrayList();
            if (this.openFirstChild) {
               TreeNode treeNode = (TreeNode)treeModel.getRoot();
               TreeNode firstChild = treeNode.getChildAt(0);
               TreeNodeRenderer nodeRenderer = this.getRendererImpl();

               try {
                  nodeRenderer.setTreeNode(firstChild);
               } catch (ClientException var8) {
               }

               String nodeID = nodeRenderer.getID();
               this.openedNodes.add(nodeID);
               if (this.uniqueId != null) {
                  this.pageContext.getSession().setAttribute(this.uniqueId + "_nodeClicked", nodeID);
               }
            }
         }

         if (this.nodeToOpen != null) {
            List openList = (List)this.pageContext.findAttribute(this.nodeToOpen);
            if (openList != null) {
               int size = openList.size();

               for (int i = 0; i < size; i++) {
                  String value = (String)openList.get(i);
                  if (!this.openedNodes.contains(value)) {
                     this.openedNodes.add(value);
                  }
               }
            }
         }

         this.setOpenedNodes();
         this.rootNode = (TreeNode)treeModel.getRoot();
         TreeNodeRenderer rootRenderer = this.getRendererImpl();

         try {
            rootRenderer.setTreeNode(this.rootNode);
         } catch (ClientException var7) {
         }

         String rootID = rootRenderer.getID();
         if (!this.openedNodes.contains(rootID)) {
            this.openedNodes.add(rootID);
         }

         this.iterateChildren(this.rootNode, TreeImageConstants.LAST_NODE_OPENED_IMAGE, 0);
         this.session.setAttribute(nVar, this.openedNodes);
         this.totalCount = this.nodes.size();
         return 2;
      }
   }

   protected abstract void setOpenedNodes();

   public void doInitBody() throws JspTagException {
      try {
         this.executeBody();
      } catch (ClientException var2) {
         throw new JspTagException(var2.getMessage());
      }
   }

   public int doAfterBody() throws JspTagException {
      if (this.currentCount < this.totalCount) {
         this.currentCount++;

         try {
            return this.executeBody();
         } catch (ClientException var2) {
            throw new JspTagException(var2.getMessage());
         }
      } else {
         return 6;
      }
   }

   private int executeBody() throws ClientException {
      if (this.currentCount < this.totalCount) {
         TreeNodeRenderer treeRenderer = (TreeNodeRenderer)this.nodes.get(this.currentCount);
         this.pageContext.setAttribute("TREE-IMAGES", this.treeImages.get(this.currentCount));
         this.setAttributes(treeRenderer);
         return 2;
      } else {
         return 6;
      }
   }

   protected void setAttributes(TreeNodeRenderer nodeRenderer) {
      String displayName = nodeRenderer.getDisplayName();
      String actionLink = nodeRenderer.getActionLink();
      String imageIcon = nodeRenderer.getImageIcon();
      String target = nodeRenderer.getTarget();
      String id = nodeRenderer.getID();
      this.nodeProps = nodeRenderer.getNodeProperties();
      if (displayName != null) {
         this.pageContext.setAttribute("DISPLAY_NAME", displayName);
      }

      if (actionLink != null) {
         this.pageContext.setAttribute("ACTION_LINK", actionLink);
      }

      if (imageIcon != null) {
         this.pageContext.setAttribute("IMAGE_ICON", imageIcon);
      }

      if (target != null) {
         this.pageContext.setAttribute("TARGET", target);
      }

      if (id != null) {
         this.pageContext.setAttribute("NODEID", id);
         String level = (String)this.levels.get(id);
         this.pageContext.setAttribute("NODE_LEVEL", level);
      }

      if (this.nodeProps != null) {
         Enumeration enum = this.nodeProps.propertyNames();

         while (enum.hasMoreElements()) {
            String propName = (String)enum.nextElement();
            Object propValue = this.nodeProps.get(propName);
            this.pageContext.setAttribute(propName, propValue);
         }
      }
   }

   protected ArrayList setImageVector(TreeNode treeNode, String image) {
      ArrayList imageVector = new ArrayList();
      imageVector.add(image);
      this.setImages(treeNode, imageVector);
      return imageVector;
   }

   protected ArrayList setImages(TreeNode treeNode, ArrayList imageVector) {
      if (treeNode != null) {
         TreeNode parent = treeNode.getParent();
         if (parent != null) {
            int childCount = parent.getChildCount();
            if (parent.getChildAt(childCount - 1).equals(treeNode)) {
               imageVector.add(0, TreeImageConstants.SPACE_IMAGE);
            } else if (this.showLines) {
               imageVector.add(0, TreeImageConstants.VERTICAL_LINE);
            } else {
               imageVector.add(0, TreeImageConstants.SPACE_IMAGE);
            }

            this.setImages(parent, imageVector);
         }

         if (treeNode == this.rootNode && this.showRootNode) {
            imageVector.add(0, TreeImageConstants.SPACE_IMAGE);
         }
      }

      return imageVector;
   }

   protected void iterateChildren(TreeNode treeNode, String img1, int level) throws JspTagException {
      TreeNodeRenderer nodeRenderer = this.getRendererImpl();

      try {
         nodeRenderer.setTreeNode(treeNode);
      } catch (ClientException var14) {
         var14.printStackTrace();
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
            if (!childNode.isLeaf()) {
               if (this.showLines) {
                  if (i == childCount - 1) {
                     this.iterateChildren(childNode, TreeImageConstants.LAST_NODE_OPENED_IMAGE, level + 1);
                  } else {
                     this.iterateChildren(childNode, TreeImageConstants.NODE_OPENED_IMAGE, level + 1);
                  }
               } else {
                  this.iterateChildren(childNode, TreeImageConstants.LAST_NODE_OPENED_IMAGE, level + 1);
               }
            } else {
               TreeNodeRenderer childRenderer = this.getRendererImpl();

               try {
                  childRenderer.setTreeNode(childNode);
               } catch (ClientException var13) {
               }

               this.nodes.add(childRenderer);
               String childID = childRenderer.getID();
               this.levels.put(childID, new Integer(level + 1).toString());
               ArrayList cVector = null;
               if (this.showLines) {
                  if (i == childCount - 1) {
                     cVector = this.setImageVector(childNode.getParent(), TreeImageConstants.LAST_LEAF_IMAGE);
                  } else {
                     cVector = this.setImageVector(childNode.getParent(), TreeImageConstants.LEAF_IMAGE);
                  }
               } else {
                  cVector = this.setImageVector(childNode.getParent(), TreeImageConstants.SPACE_IMAGE);
               }

               this.treeImages.add(cVector);
            }
         }
      } else {
         TreeNode parentNode = treeNode.getParent();
         if (parentNode != null) {
            int childs = parentNode.getChildCount();
            ArrayList imageVector = null;
            if (this.showLines) {
               if (parentNode.getChildAt(childs - 1) == treeNode) {
                  imageVector = this.setImageVector(treeNode.getParent(), TreeImageConstants.LAST_NODE_CLOSED_IMAGE);
               } else {
                  imageVector = this.setImageVector(treeNode.getParent(), TreeImageConstants.NODE_CLOSED_IMAGE);
               }
            } else {
               imageVector = this.setImageVector(treeNode.getParent(), TreeImageConstants.LAST_NODE_CLOSED_IMAGE);
            }

            this.treeImages.add(imageVector);
         }
      }
   }

   public int doEndTag() throws JspTagException {
      try {
         this.bodyContent.writeOut(this.bodyContent.getEnclosingWriter());
      } catch (Exception var3) {
         throw new JspTagException("Error in writing to the output" + var3);
      }

      if (this.nodeProps != null) {
         Enumeration enum = this.nodeProps.propertyNames();

         while (enum.hasMoreElements()) {
            String propName = (String)enum.nextElement();
            this.pageContext.removeAttribute(propName);
         }
      }

      return 6;
   }

   public TreeNodeRenderer getRendererImpl() throws JspTagException {
      TreeNodeRenderer instance = null;

      try {
         instance = (TreeNodeRenderer)this.util.createInstance(this.rendererClass);
         if (instance instanceof AdvancedTreeNodeRenderer) {
            ((AdvancedTreeNodeRenderer)instance).setPageContext(this.pageContext);
         }

         return instance;
      } catch (ClientException var3) {
         throw new JspTagException(var3.getMessage());
      }
   }

   private void setNodeVar() {
      this.nodeVar = new StringBuffer();
      if (this.dataSource != null) {
         this.nodeVar.append(this.dataSource);
      }

      this.nodeVar.append("_");
      if (this.showLines) {
         this.nodeVar.append("showLines");
      } else {
         this.nodeVar.append("hideLines");
      }

      this.nodeVar.append("_");
      if (this.showRootNode) {
         this.nodeVar.append("showRootNode");
      } else {
         this.nodeVar.append("hideRootNode");
      }
   }

   public String getKey() {
      return this.uniqueId != null ? this.uniqueId : this.nodeVar.toString();
   }

   public String getUniqueId() {
      return this.uniqueId;
   }

   public void setUniqueId(String uniqueIdArg) {
      this.uniqueId = uniqueIdArg;
   }

   protected String getStateParameter(String parameter) {
      return this.uniqueId == null ? this.request.getParameter(parameter) : (String)this.session.getAttribute(this.uniqueId + "_" + parameter);
   }

   protected String getCurrentStateParameter(String parameter) {
      if (this.uniqueId == null) {
         return this.request.getParameter(parameter);
      } else {
         String attribute = (String)this.session.getAttribute(this.uniqueId + "_" + parameter);
         this.session.removeAttribute(this.uniqueId + "_" + parameter);
         return attribute;
      }
   }
}
