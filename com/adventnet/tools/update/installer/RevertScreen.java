package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Properties;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.border.BevelBorder;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;

public class RevertScreen extends JPanel implements ParameterChangeListener {
   private boolean initialized = false;
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel11 = null;
   JPanel JPanel31 = null;
   JLabel OptionalPatchImage = null;
   JTextArea uninstallLabel = null;
   JLabel JLabel3 = null;
   ContextSensitiveHelpButton revertHelpButton = null;
   JScrollPane JScrollPane1 = null;
   JTree versionTree = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;

   public void stop() {
      if (this.running) {
         this.running = false;
      }
   }

   public void start() {
      if (!this.running) {
         this.running = true;
      }
   }

   public void init() {
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 462, this.getPreferredSize().height + 376));
         this.setSize(this.getPreferredSize());
         Container container = this;
         this.setLayout(new BorderLayout());

         try {
            this.initVariables();
            this.setUpGUI(container);
            this.setUpProperties();
            this.setUpConnections();
         } catch (Exception var3) {
            this.showStatus("Error in init method", var3);
         }

         this.initialized = true;
         this.setHelpFiles();
         this.versionTree.setModel(new DefaultTreeModel(new DefaultMutableTreeNode("Service Pack")));
         this.expandTree();
      }
   }

   public String getParameter(String input) {
      if (this.po != null && this.po.getParameter(input) != null) {
         return (String)this.po.getParameter(input);
      } else {
         String value = null;
         if (this.applet != null) {
            value = this.applet.getParameter(input);
         } else {
            value = (String)Utility.getParameter(input);
         }

         if (value == null) {
         }

         return value;
      }
   }

   public void setUpProperties() {
      try {
         this.JPanel11.setBorder(new BevelBorder(0));
      } catch (Exception var7) {
         this.showStatus("Exception while setting properties for bean " + this.JPanel11, var7);
      }

      try {
         this.OptionalPatchImage.setHorizontalAlignment(2);
         this.OptionalPatchImage.setForeground(new Color(-16777216));
         this.OptionalPatchImage.setHorizontalTextPosition(4);
         this.OptionalPatchImage.setVerticalTextPosition(0);
      } catch (Exception var6) {
         this.showStatus("Exception while setting properties for bean " + this.OptionalPatchImage, var6);
      }

      this.OptionalPatchImage.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/context_install.png", this.applet, true));
      this.OptionalPatchImage.setFont(UpdateManagerUtil.getFont());

      try {
         this.uninstallLabel.setForeground(new Color(-16777216));
         this.uninstallLabel.setWrapStyleWord(true);
         this.uninstallLabel.setLineWrap(true);
         this.uninstallLabel.setBackground(new Color(-3355444));
         this.uninstallLabel.setEditable(false);
         this.uninstallLabel
            .setText(
               "Note that Service Pack  ...........  and its dependent (as shown below) will be automatically removed after uninstallation.If you donot want to proceed click 'Cancel' button."
            );
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + this.uninstallLabel, var5);
      }

      this.uninstallLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel3.setHorizontalAlignment(2);
         this.JLabel3.setForeground(new Color(-16777216));
         this.JLabel3.setHorizontalTextPosition(4);
         this.JLabel3.setText(CommonUtil.getString("Uninstall"));
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.JLabel3, var4);
      }

      this.JLabel3.setFont(UpdateManagerUtil.getBoldFont());

      try {
         this.revertHelpButton.setHorizontalTextPosition(4);
         this.revertHelpButton.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/context_help.png", this.applet, true));
         this.revertHelpButton.setText("");
         this.revertHelpButton.setPreferredSize(new Dimension(32, 27));
         this.revertHelpButton.setMinimumSize(new Dimension(32, 27));
         this.revertHelpButton.setMaximumSize(new Dimension(32, 27));
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.revertHelpButton, var3);
      }

      this.revertHelpButton.setFont(UpdateManagerUtil.getFont());

      try {
         this.versionTree.setEnabled(false);
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.versionTree, var2);
      }

      this.versionTree.setCellRenderer(new VersionTreeRenderer());
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.JPanel11 = new JPanel();
      this.JPanel31 = new JPanel();
      this.OptionalPatchImage = new JLabel();
      this.uninstallLabel = new JTextArea();
      this.JLabel3 = new JLabel();
      this.revertHelpButton = new ContextSensitiveHelpButton(
         "./com/adventnet/tools/update/installer/images/help_icon.png", "./com/adventnet/tools/update/installer/images/no_help_icon.png"
      );
      this.JScrollPane1 = new JScrollPane();
      this.versionTree = new JTree();
      this.initializeParameters();
      this.revertHelpButton = ContextSensitiveHelpButton.getHelpButton(
         UpdateManagerUtil.getHelpXmlFilePath(),
         UpdateManagerUtil.getHelpHtmlFilePath(),
         "./com/adventnet/tools/update/installer/images/help_icon.png",
         "./com/adventnet/tools/update/installer/images/no_help_icon.png"
      );
      this.revertHelpButton.setHelpWindowSize(new Dimension(400, 75));
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(10, 10, 10, 10);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.JPanel11, this.cons);
      this.JPanel11.setLayout(new GridBagLayout());
      this.inset = new Insets(7, 7, 0, 7);
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 11, 1, this.inset, 0, 0);
      this.JPanel11.add(this.JPanel31, this.cons);
      this.JPanel31.setLayout(new GridBagLayout());
      this.inset = new Insets(2, 5, 0, 10);
      this.setConstraints(0, 0, 1, 2, 0.0, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel31.add(this.OptionalPatchImage, this.cons);
      this.inset = new Insets(5, 10, 0, 10);
      this.setConstraints(1, 1, 2, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.JPanel31.add(this.uninstallLabel, this.cons);
      this.inset = new Insets(2, 10, 0, 20);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel31.add(this.JLabel3, this.cons);
      this.inset = new Insets(0, 90, 20, 0);
      this.setConstraints(2, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
      this.JPanel31.add(this.revertHelpButton, this.cons);
      this.inset = new Insets(7, 13, 13, 13);
      this.setConstraints(0, 1, 1, 1, 0.1, 0.1, 10, 1, this.inset, 0, 0);
      this.JPanel11.add(this.JScrollPane1, this.cons);
      this.JScrollPane1.getViewport().add(this.versionTree);
   }

   public void setUpConnections() {
   }

   public void showStatus(String message) {
      System.out.println("Internal Error :" + message);
   }

   public void showStatus(String message, Exception ex) {
      System.out.println("Internal Error :" + message);
      ex.printStackTrace();
   }

   public void setProperties(Properties props) {
      if (this.po != null) {
         this.po.setParameters(props);
      }
   }

   @Override
   public void setParameterObject(ParameterObject paramObj) {
      this.po = paramObj;
      this.initializeParameters();
   }

   private void initializeParameters() {
      if (this.po != null) {
         this.po.addParameterChangeListener(this);
      }
   }

   @Override
   public void destroy() {
      if (this.po != null) {
         this.po.removeParameterChangeListener(this);
      }
   }

   @Override
   public void parameterChanged(ParameterObject paramObj) {
   }

   public void setConstraints(int x, int y, int width, int height, double wtX, double wtY, int anchor, int fill, Insets inset, int padX, int padY) {
      this.cons.gridx = x;
      this.cons.gridy = y;
      this.cons.gridwidth = width;
      this.cons.gridheight = height;
      this.cons.weightx = wtX;
      this.cons.weighty = wtY;
      this.cons.anchor = anchor;
      this.cons.fill = fill;
      this.cons.insets = inset;
      this.cons.ipadx = padX;
      this.cons.ipady = padY;
   }

   public RevertScreen() {
      this.init();
   }

   public RevertScreen(Applet applet) {
      this.applet = applet;
      this.init();
   }

   private void setHelpFiles() {
      this.versionTree.setName("RevertScreen_JList1");
   }

   public void expandTree() {
      for (int row = 0; row < this.versionTree.getRowCount(); row++) {
         this.versionTree.expandRow(row);
      }

      this.versionTree.updateUI();
   }
}
