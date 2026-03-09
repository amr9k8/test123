package com.adventnet.idioms.treetolist;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.event.TreeSelectionListener;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;

public class TreeToList extends JPanel implements ActionListener, TreeSelectionListener, ListSelectionListener {
   private JButton addButton = new JButton("Right");
   private JButton removeButton = new JButton("Left");
   private GridBagConstraints cons = null;
   private JScrollPane treeScrollPane = new JScrollPane();
   private JScrollPane listScrollPane = new JScrollPane();
   private JPanel treePanel = new JPanel();
   private JPanel listPanel = new JPanel();
   private JPanel centerPanel = new JPanel();
   private JTree tree = null;
   private JList list = null;
   private TreeToListModel ttlModel = null;
   private boolean multiSelectionAllowed = true;
   private JLabel treeLabel = null;
   private JLabel listLabel = null;

   public TreeToList() {
      this(new JTree());
   }

   public TreeToList(JTree var1) {
      this.list = new JList();
      this.setTree(var1);
      this.addListeners();
   }

   private void addListeners() {
      this.list.addListSelectionListener(this);
      this.addButton.addActionListener(this);
      this.removeButton.addActionListener(this);
   }

   private void initialize() {
      this.addButton.setActionCommand("Add");
      this.addButton.setName("TreeToList_Add");
      this.removeButton.setActionCommand("Remove");
      this.removeButton.setName("TreeToList_Remove");
      this.cons = new GridBagConstraints();
      this.removeButton.setEnabled(false);
      this.addButton.setEnabled(false);
      this.tree.addTreeSelectionListener(this);
      this.list.setModel(this.getModel().getListModel());
      Object var1 = null;
      this.treePanel.setLayout(new BorderLayout());
      this.listPanel.setLayout(new BorderLayout());
      this.treeLabel = new JLabel("TreeText");
      this.listLabel = new JLabel("ListText");
      this.treePanel.add(this.treeScrollPane, "Center");
      this.treePanel.add(this.treeLabel, "North");
      this.listPanel.add(this.listScrollPane, "Center");
      this.listPanel.add(this.listLabel, "North");
      this.treePanel.setMinimumSize(new Dimension(200, 200));
      this.listPanel.setMinimumSize(new Dimension(200, 200));
      this.centerPanel.setLayout(new GridBagLayout());
      var1 = new Insets(0, 0, 0, 0);
      this.setConstraints(0, 0, 1, 2, 0.5, 0.2, 11, 1, (Insets)var1, 0, 0);
      this.centerPanel.add(this.treePanel, this.cons);
      this.treeScrollPane.getViewport().add(this.tree);
      var1 = new Insets(0, 0, 0, 0);
      this.setConstraints(2, 0, 1, 2, 0.5, 0.2, 11, 1, (Insets)var1, 0, 0);
      this.centerPanel.add(this.listPanel, this.cons);
      this.listScrollPane.getViewport().add(this.list);
      var1 = new Insets(0, 2, 4, 4);
      this.setConstraints(1, 0, 1, 1, 0.0, 0.5, 15, 0, (Insets)var1, 0, 0);
      this.centerPanel.add(this.addButton, this.cons);
      var1 = new Insets(2, 0, 4, 4);
      this.setConstraints(1, 1, 1, 1, 0.0, 0.5, 11, 0, (Insets)var1, 0, 0);
      this.centerPanel.add(this.removeButton, this.cons);
      this.setLayout(new BorderLayout());
      this.add(this.centerPanel, "Center");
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

   public JList getList() {
      return this.list;
   }

   public void setTree(JTree var1) {
      this.tree = var1;
      this.initialize();
      this.repaint();
   }

   public JTree getTree() {
      return this.tree;
   }

   public void setModel(TreeToListModel var1) {
      this.ttlModel = var1;
      this.list.setModel(this.ttlModel.getListModel());
   }

   public TreeToListModel getModel() {
      if (this.ttlModel == null) {
         this.ttlModel = new DefaultTreeToListModel();
      }

      return this.ttlModel;
   }

   public void actionPerformed(ActionEvent var1) {
      if (var1.getSource() == this.addButton) {
         if (this.multiSelectionAllowed) {
            TreePath[] var2 = this.tree.getSelectionPaths();
            if (var2 != null) {
               for (int var3 = 0; var3 < var2.length; var3++) {
                  TreeNode var4 = (TreeNode)var2[var3].getLastPathComponent();
                  this.ttlModel.addOption(var4);
               }
            }

            this.list.setSelectedIndex(this.ttlModel.getListModel().getSize() - 1);
            this.addButton.setEnabled(false);
            this.removeButton.setEnabled(true);
         } else {
            TreeNode var6 = (TreeNode)this.tree.getLastSelectedPathComponent();
            this.ttlModel.addOption(var6);
            this.list.setSelectedIndex(this.ttlModel.getListModel().getSize() - 1);
            this.addButton.setEnabled(false);
            this.removeButton.setEnabled(true);
         }
      } else if (var1.getSource() == this.removeButton) {
         Object[] var7 = this.list.getSelectedValues();
         boolean var8 = false;
         int var10 = 0;
         if (var7.length == 1) {
            var8 = true;
            var10 = this.ttlModel.getListModel().indexOf(var7[0]);
            if (var10 != 0) {
               var10--;
            }
         }

         if (var7 != null) {
            for (int var5 = 0; var5 < var7.length; var5++) {
               this.ttlModel.removeOption(var7[var5]);
            }

            this.addButton.setEnabled(true);
            this.removeButton.setEnabled(false);
         }
      }
   }

   public void valueChanged(TreeSelectionEvent var1) {
      if (!this.list.getSelectionModel().isSelectionEmpty()) {
         this.list.getSelectionModel().clearSelection();
      }

      TreePath[] var2 = var1.getPaths();

      for (int var3 = 0; var3 < var2.length; var3++) {
         Object var4 = null;
         if (var2[var3] == null) {
            this.addButton.setEnabled(false);
            return;
         }

         var4 = (TreeNode)var2[var3].getLastPathComponent();
         if (this.ttlModel.isNodeAddable((TreeNode)var4)) {
            if (!this.isNodeAdded((TreeNode)var4)) {
               this.addButton.setEnabled(true);
               this.removeButton.setEnabled(false);
               return;
            }

            this.list.removeListSelectionListener(this);
            this.list.setSelectedValue(this.ttlModel.getObjectToAdd((TreeNode)var4), true);
            this.list.addListSelectionListener(this);
            this.addButton.setEnabled(false);
            this.removeButton.setEnabled(true);
         } else {
            this.addButton.setEnabled(false);
            this.removeButton.setEnabled(true);
         }
      }
   }

   public void valueChanged(ListSelectionEvent var1) {
      this.addButton.setEnabled(false);
      this.tree.removeTreeSelectionListener(this);
      if (this.list != null) {
         if (this.list.getSelectedValue() instanceof TreeNode) {
            TreeNode var2 = (TreeNode)this.list.getSelectedValue();
            if (var2 != null) {
               TreePath var3 = new TreePath(this.getPathToRoot(var2, 0));
               this.tree.setSelectionPath(var3);
               this.tree.scrollPathToVisible(var3);
               this.removeButton.setEnabled(true);
               this.addButton.setEnabled(false);
            } else {
               this.removeButton.setEnabled(false);
               this.addButton.setEnabled(true);
            }
         } else {
            this.addButton.setEnabled(false);
            this.removeButton.setEnabled(true);
         }

         this.tree.addTreeSelectionListener(this);
      }
   }

   public boolean isNodeAdded(TreeNode var1) {
      return this.ttlModel.getListModel().contains(this.ttlModel.getObjectToAdd(var1));
   }

   private TreeNode[] getPathToRoot(TreeNode var1, int var2) {
      TreeNode[] var3;
      if (var1 == null) {
         if (var2 == 0) {
            return null;
         }

         var3 = new TreeNode[var2];
      } else {
         var3 = this.getPathToRoot(var1.getParent(), ++var2);
         var3[var3.length - var2] = var1;
      }

      return var3;
   }

   public void setTreeLabelText(String var1) {
      this.treeLabel.setText(var1);
   }

   public String getTreeLabelText() {
      return this.treeLabel.getText();
   }

   public void setListLabelText(String var1) {
      this.listLabel.setText(var1);
   }

   public String getListLabelText() {
      return this.listLabel.getText();
   }

   public static void main(String[] var0) {
      JFrame var1 = new JFrame();
      JTree var2 = new JTree();
      TreeToList var3 = new TreeToList();
      var3.setTree(var2);
      DefaultTreeToListModel var4 = new DefaultTreeToListModel();
      DefaultListModel var5 = new DefaultListModel();
      var4.setListModel(var5);
      var3.setModel(var4);
      var1.getContentPane().add(var3);
      JButton var6 = new JButton("Click");
      var6.addActionListener(new TreeToList$1());
      var1.getContentPane().add(var6, "South");
      var1.setSize(400, 400);
      var1.setVisible(true);
   }
}
