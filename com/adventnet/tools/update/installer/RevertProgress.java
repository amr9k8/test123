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
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JSeparator;
import javax.swing.border.BevelBorder;

public class RevertProgress extends JPanel implements ParameterChangeListener {
   private boolean initialized = false;
   private static Logger out = Logger.getLogger(RevertProgress.class.getName());
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel1 = null;
   JPanel JPanel41 = null;
   JPanel JPanel31 = null;
   JProgressBar revertProgressBar = null;
   JLabel percenLabel = null;
   public JLabel mainLabel = null;
   public JLabel subLabel = null;
   JLabel fileLabel = null;
   JCheckBox closeCheckBox = null;
   JLabel animationLabel = null;
   JPanel JPanel2 = null;
   JLabel JLabel1 = null;
   JSeparator JSeparator1 = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   private static RevertProgress revertProgress = null;
   private int mainLabelLength = 0;
   private int subLabelLength = 0;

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
         this.JPanel1.setBorder(new BevelBorder(0));
      } catch (Exception var9) {
         this.showStatus("Exception while setting properties for bean " + this.JPanel1, var9);
      }

      this.revertProgressBar.setFont(UpdateManagerUtil.getFont());

      try {
         this.percenLabel.setHorizontalAlignment(2);
         this.percenLabel.setForeground(new Color(-16777216));
         this.percenLabel.setHorizontalTextPosition(4);
         this.percenLabel.setText(" ");
      } catch (Exception var8) {
         this.showStatus("Exception while setting properties for bean " + this.percenLabel, var8);
      }

      this.percenLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.mainLabel.setHorizontalAlignment(2);
         this.mainLabel.setForeground(new Color(-16777216));
         this.mainLabel.setHorizontalTextPosition(4);
         this.mainLabel.setText("Uninstalling ");
      } catch (Exception var7) {
         this.showStatus("Exception while setting properties for bean " + this.mainLabel, var7);
      }

      this.mainLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.subLabel.setHorizontalAlignment(2);
         this.subLabel.setForeground(new Color(-16777216));
         this.subLabel.setHorizontalTextPosition(4);
         this.subLabel.setText("");
      } catch (Exception var6) {
         this.showStatus("Exception while setting properties for bean " + this.subLabel, var6);
      }

      this.subLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.fileLabel.setHorizontalAlignment(2);
         this.fileLabel.setForeground(new Color(-16777216));
         this.fileLabel.setHorizontalTextPosition(4);
         this.fileLabel.setText("  ");
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + this.fileLabel, var5);
      }

      this.fileLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.closeCheckBox.setHorizontalTextPosition(4);
         this.closeCheckBox.setText(CommonUtil.getString("Automatically close after uninstallation"));
         this.closeCheckBox.setMnemonic('A');
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.closeCheckBox, var4);
      }

      this.closeCheckBox.setSelected(false);
      this.closeCheckBox.setFont(UpdateManagerUtil.getFont());

      try {
         this.animationLabel.setForeground(new Color(-16777216));
         this.animationLabel.setHorizontalAlignment(0);
         this.animationLabel.setHorizontalTextPosition(0);
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.animationLabel, var3);
      }

      this.animationLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel1.setHorizontalAlignment(2);
         this.JLabel1.setForeground(new Color(-16777216));
         this.JLabel1.setHorizontalTextPosition(4);
         this.JLabel1.setText(CommonUtil.getString("Uninstallation status"));
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.JLabel1, var2);
      }

      this.JLabel1.setFont(UpdateManagerUtil.getBoldFont());
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.JPanel1 = new JPanel();
      this.JPanel41 = new JPanel();
      this.JPanel31 = new JPanel();
      this.revertProgressBar = new JProgressBar();
      this.percenLabel = new JLabel();
      this.mainLabel = new JLabel();
      this.subLabel = new JLabel();
      this.fileLabel = new JLabel();
      this.closeCheckBox = new JCheckBox();
      this.animationLabel = new JLabel();
      this.JPanel2 = new JPanel();
      this.JLabel1 = new JLabel();
      this.JSeparator1 = new JSeparator();
      this.initializeParameters();
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(10, 10, 10, 10);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.JPanel1, this.cons);
      this.JPanel1.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 10, 10, 10);
      this.setConstraints(0, 1, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.JPanel1.add(this.JPanel41, this.cons);
      this.JPanel41.setLayout(new BorderLayout(5, 5));
      this.JPanel41.add(this.JPanel31, "South");
      this.JPanel31.setLayout(new GridBagLayout());
      this.setConstraints(
         0, 5, this.cons.gridwidth, this.cons.gridheight, this.cons.weightx, this.cons.weighty, this.cons.anchor, this.cons.fill, new Insets(10, 0, 0, 0), 0, 0
      );
      this.JPanel31.add(this.closeCheckBox, this.cons);
      this.setConstraints(0, 4, 0, this.cons.gridheight, this.cons.weightx, this.cons.weighty, this.cons.anchor, this.cons.fill, this.cons.insets, 0, 0);
      this.JPanel31.add(this.subLabel, this.cons);
      this.setConstraints(0, 3, 1, 1, 0.1, 0.0, 10, 2, new Insets(10, 0, 0, 10), 0, 0);
      this.JPanel31.add(this.revertProgressBar, this.cons);
      this.setConstraints(1, 3, 1, 1, 0.0, 0.0, 10, 2, new Insets(10, 0, 0, 10), 0, 0);
      this.JPanel31.add(this.percenLabel, this.cons);
      this.setConstraints(0, 2, 0, this.cons.gridheight, this.cons.weightx, this.cons.weighty, this.cons.anchor, this.cons.fill, new Insets(10, 0, 0, 0), 0, 0);
      this.JPanel31.add(this.fileLabel, this.cons);
      this.setConstraints(0, 1, 0, this.cons.gridheight, this.cons.weightx, this.cons.weighty, this.cons.anchor, this.cons.fill, new Insets(10, 0, 0, 0), 0, 0);
      this.JPanel31.add(this.mainLabel, this.cons);
      this.JPanel41.add(this.animationLabel, "Center");
      this.inset = new Insets(10, 10, 0, 10);
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.JPanel2, this.cons);
      this.JPanel2.setLayout(new GridBagLayout());
      this.inset = new Insets(10, 0, 10, 10);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel2.add(this.JLabel1, this.cons);
      this.inset = new Insets(5, 0, 5, 0);
      this.setConstraints(0, 1, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel2.add(this.JSeparator1, this.cons);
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

   public RevertProgress() {
      this.init();
      revertProgress = this;
   }

   public RevertProgress(Applet applet) {
      this.applet = applet;
      this.init();
      revertProgress = this;
   }

   public static RevertProgress getInstance() {
      return revertProgress;
   }

   public void setFileLabelText(String fileName) {
      try {
         this.fileLabel.setText(fileName);
      } catch (NullPointerException var3) {
         out.log(
            Level.INFO,
            "Null Pointer exception occurred while setting the file name {0} in Revert Progress in UI due to JRE issue.Hence not setting the fileName in UI",
            fileName
         );
      }
   }

   public void setMainLabelText(String fileName) {
      this.setMainLabelText(fileName, 0, null);
   }

   public void setMainLabelText(String fileName, int fontSize, String fontColor) {
      if (fileName != null) {
         fileName = UpdateManagerUtil.getNewText(fileName, fontSize, fontColor);
         this.mainLabelLength = fileName.length();
         int newWidth = UpdateManagerUtil.getTextWidth(fontSize, this.subLabelLength, this.mainLabelLength);
         UpdateManagerUtil.resizeThirdPanel(newWidth, newWidth);
      }

      this.mainLabel.setText(fileName);
   }

   public void setSubLabelText(String fileName, int fontSize, String fontColor) {
      if (fileName != null) {
         fileName = UpdateManagerUtil.getNewText(fileName, fontSize, fontColor);
         this.subLabelLength = fileName.length();
         int newWidth = UpdateManagerUtil.getTextWidth(fontSize, this.subLabelLength, this.mainLabelLength);
         UpdateManagerUtil.resizeThirdPanel(newWidth, newWidth);
      }

      this.subLabel.setText(fileName);
   }

   public void setPercenLabelText(String fileName) {
      this.percenLabel.setText(fileName);
   }

   public void setPercenStatus(int status) {
      this.revertProgressBar.setValue(status);
   }

   public void setDefaultCursor() {
      UninstallUI unin = (UninstallUI)this.getTopLevelAncestor();
      unin.setDefaultCursor();
   }

   public void updateTheVersion() {
      UninstallUI unin = (UninstallUI)this.getTopLevelAncestor();
      if (this.closeCheckBox.isSelected()) {
         unin.updateTheVersion(true);
      } else {
         unin.updateTheVersion(false);
      }
   }

   public void updateImage(String imgPath) {
      this.animationLabel.setIcon(Utility.findImage(imgPath, this.applet, true));
   }
}
