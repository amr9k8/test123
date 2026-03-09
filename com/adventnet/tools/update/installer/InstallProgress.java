package com.adventnet.tools.update.installer;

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
import javax.swing.border.EmptyBorder;

public class InstallProgress extends JPanel implements ParameterChangeListener {
   private boolean initialized = false;
   private static Logger out = Logger.getLogger(InstallProgress.class.getName());
   private Applet applet = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   static BuilderResourceBundle resourceBundle = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel1 = null;
   JPanel JPanel4 = null;
   JPanel JPanel3 = null;
   public JProgressBar installProgressBar = null;
   public JLabel percenLabel = null;
   public JLabel mainLabel = null;
   JCheckBox closeCheckBox = null;
   JLabel fileLabel = null;
   JLabel animationLabel = null;
   JPanel JPanel5 = null;
   JLabel JLabel4 = null;
   JLabel installDirLabel = null;
   JLabel JLabel8 = null;
   JLabel ppmSizeLabel = null;
   JPanel JPanel2 = null;
   JLabel JLabel1 = null;
   JSeparator JSeparator1 = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   public JLabel subLabel = null;
   private int mainLabelLength = 0;
   private int subLabelLength = 0;
   private boolean testbool;
   private static InstallProgress installProgress = null;

   public InstallProgress() {
      this.init();
      installProgress = this;
   }

   public InstallProgress(Applet applet) {
      this.applet = applet;
      this.init();
      installProgress = this;
   }

   public void init() {
      if (this.getParameter("RESOURCE_PROPERTIES") != null) {
         this.localePropertiesFileName = this.getParameter("RESOURCE_PROPERTIES");
      }

      resourceBundle = Utility.getBundle(this.localePropertiesFileName, this.getParameter("RESOURCE_LOCALE"), this.applet);
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 538, this.getPreferredSize().height + 517));
         this.setSize(this.getPreferredSize());
         Container container = this;
         this.setLayout(new BorderLayout());

         try {
            this.initVariables();
            this.setUpGUI(container);
            this.setUpProperties();
            this.setUpConnections();
         } catch (Exception var3) {
            this.showStatus(resourceBundle.getString("Error in init method"), var3);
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
            if (input.equals("RESOURCE_LOCALE")) {
               value = "en_US";
            }

            if (input.equals("RESOURCE_PROPERTIES")) {
               value = "UpdateManagerResources";
            }
         }

         return value;
      }
   }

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

   public void setProperties(Properties props) {
      if (this.po != null) {
         this.po.setParameters(props);
      }
   }

   public void setUpProperties() {
      try {
         this.JPanel1.setBorder(new BevelBorder(0));
      } catch (Exception var13) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JPanel1, var13);
      }

      this.installProgressBar.setFont(UpdateManagerUtil.getFont());

      try {
         this.percenLabel.setHorizontalAlignment(2);
         this.percenLabel.setForeground(new Color(-16777216));
         this.percenLabel.setHorizontalTextPosition(4);
         this.percenLabel.setText(resourceBundle.getString("  "));
      } catch (Exception var12) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.percenLabel, var12);
      }

      this.percenLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.mainLabel.setHorizontalAlignment(2);
         this.mainLabel.setForeground(new Color(-16777216));
         this.mainLabel.setHorizontalTextPosition(4);
         this.mainLabel.setText(resourceBundle.getString(" "));
      } catch (Exception var11) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.mainLabel, var11);
      }

      this.mainLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.subLabel.setHorizontalAlignment(2);
         this.subLabel.setForeground(new Color(-16777216));
         this.subLabel.setHorizontalTextPosition(4);
         this.subLabel.setText(resourceBundle.getString(""));
      } catch (Exception var10) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.subLabel, var10);
      }

      this.subLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.closeCheckBox.setHorizontalTextPosition(4);
         this.closeCheckBox.setMnemonic(86);
         this.closeCheckBox.setText(resourceBundle.getString("View Readme and Installed files."));
      } catch (Exception var9) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.closeCheckBox, var9);
      }

      this.closeCheckBox.setSelected(true);
      this.closeCheckBox.setFont(UpdateManagerUtil.getFont());

      try {
         this.fileLabel.setHorizontalAlignment(2);
         this.fileLabel.setForeground(new Color(-16777216));
         this.fileLabel.setHorizontalTextPosition(4);
         this.fileLabel.setText(resourceBundle.getString(" "));
      } catch (Exception var8) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.fileLabel, var8);
      }

      this.fileLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.animationLabel.setForeground(new Color(-16777216));
         this.animationLabel.setHorizontalTextPosition(4);
         this.animationLabel.setHorizontalAlignment(0);
      } catch (Exception var7) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.animationLabel, var7);
      }

      this.animationLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel4.setHorizontalAlignment(2);
         this.JLabel4.setForeground(new Color(-16777216));
         this.JLabel4.setHorizontalTextPosition(4);
         this.JLabel4.setText(resourceBundle.getString("  Installation Path :"));
      } catch (Exception var6) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel4, var6);
      }

      this.JLabel4.setFont(UpdateManagerUtil.getFont());

      try {
         this.installDirLabel.setForeground(new Color(-16777216));
         this.installDirLabel.setText(resourceBundle.getString(" "));
         this.installDirLabel.setBorder(new EmptyBorder(0, 0, 0, 0));
         this.installDirLabel.setBackground(new Color(-3355444));
         this.installDirLabel.setEnabled(true);
      } catch (Exception var5) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installDirLabel, var5);
      }

      this.installDirLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel8.setHorizontalAlignment(2);
         this.JLabel8.setForeground(new Color(-16777216));
         this.JLabel8.setHorizontalTextPosition(4);
         this.JLabel8.setText(resourceBundle.getString("Service Pack Size :"));
      } catch (Exception var4) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel8, var4);
      }

      this.JLabel8.setFont(UpdateManagerUtil.getFont());

      try {
         this.ppmSizeLabel.setHorizontalAlignment(2);
         this.ppmSizeLabel.setForeground(new Color(-16777216));
         this.ppmSizeLabel.setHorizontalTextPosition(4);
         this.ppmSizeLabel.setText(resourceBundle.getString(""));
      } catch (Exception var3) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.ppmSizeLabel, var3);
      }

      this.ppmSizeLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel1.setHorizontalAlignment(2);
         this.JLabel1.setForeground(new Color(-16777216));
         this.JLabel1.setHorizontalTextPosition(4);
         this.JLabel1.setText(resourceBundle.getString("Installation Status"));
      } catch (Exception var2) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel1, var2);
      }

      this.JLabel1.setFont(UpdateManagerUtil.getBoldFont());
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.JPanel1 = new JPanel();
      this.JPanel4 = new JPanel();
      this.JPanel3 = new JPanel();
      this.installProgressBar = new JProgressBar();
      this.percenLabel = new JLabel();
      this.mainLabel = new JLabel();
      this.subLabel = new JLabel();
      this.closeCheckBox = new JCheckBox();
      this.fileLabel = new JLabel();
      this.animationLabel = new JLabel();
      this.JPanel5 = new JPanel();
      this.JLabel4 = new JLabel();
      this.installDirLabel = new JLabel();
      this.JLabel8 = new JLabel();
      this.ppmSizeLabel = new JLabel();
      this.JPanel2 = new JPanel();
      this.JLabel1 = new JLabel();
      this.JSeparator1 = new JSeparator();
      this.initializeParameters();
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

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(10, 10, 10, 10);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.JPanel1, this.cons);
      this.JPanel1.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 10, 10, 10);
      this.setConstraints(0, 1, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.JPanel1.add(this.JPanel4, this.cons);
      this.JPanel4.setLayout(new BorderLayout(5, 5));
      this.JPanel4.add(this.JPanel3, "South");
      this.JPanel3.setLayout(new GridBagLayout());
      this.setConstraints(
         0, 5, this.cons.gridwidth, this.cons.gridheight, this.cons.weightx, this.cons.weighty, this.cons.anchor, this.cons.fill, new Insets(10, 0, 0, 0), 0, 0
      );
      this.JPanel3.add(this.closeCheckBox, this.cons);
      this.setConstraints(0, 4, 0, this.cons.gridheight, this.cons.weightx, this.cons.weighty, this.cons.anchor, this.cons.fill, this.cons.insets, 0, 0);
      this.JPanel3.add(this.subLabel, this.cons);
      this.setConstraints(0, 3, 1, 1, 0.1, 0.0, 10, 2, new Insets(10, 0, 0, 10), 0, 0);
      this.JPanel3.add(this.installProgressBar, this.cons);
      this.setConstraints(1, 3, 1, 1, 0.0, 0.0, 10, 2, new Insets(10, 0, 0, 10), 0, 0);
      this.JPanel3.add(this.percenLabel, this.cons);
      this.setConstraints(0, 2, 0, this.cons.gridheight, this.cons.weightx, this.cons.weighty, this.cons.anchor, this.cons.fill, new Insets(10, 0, 0, 0), 0, 0);
      this.JPanel3.add(this.fileLabel, this.cons);
      this.setConstraints(0, 1, 0, this.cons.gridheight, this.cons.weightx, this.cons.weighty, this.cons.anchor, this.cons.fill, new Insets(10, 0, 0, 0), 0, 0);
      this.JPanel3.add(this.mainLabel, this.cons);
      this.JPanel4.add(this.animationLabel, "Center");
      this.JPanel4.add(this.JPanel5, "North");
      this.JPanel5.setLayout(new GridBagLayout());
      this.inset = new Insets(0, 0, 0, 5);
      this.setConstraints(0, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
      this.JPanel5.add(this.JLabel4, this.cons);
      this.inset = new Insets(0, 0, 0, 0);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel5.add(this.installDirLabel, this.cons);
      this.inset = new Insets(0, 0, 0, 5);
      this.setConstraints(0, 1, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
      this.JPanel5.add(this.JLabel8, this.cons);
      this.inset = new Insets(0, 0, 0, 0);
      this.setConstraints(1, 1, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel5.add(this.ppmSizeLabel, this.cons);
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

   public boolean showReadme() {
      return this.testbool;
   }

   public static InstallProgress getInstance() {
      return installProgress;
   }

   public void setFileLabelText(String fileName) {
      try {
         this.fileLabel.setText(fileName);
      } catch (NullPointerException var3) {
         out.log(
            Level.INFO, "Null Pointer exception occurred while setting the file name {0} in UI due to JRE issue.Hence not setting the fileName in UI", fileName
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

   public void setSubLabelText(String fileName) {
      this.setSubLabelText(fileName, 0, null);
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
      this.installProgressBar.setValue(status);
   }

   public void setInstallDirectory(String dir) {
      this.installDirLabel.setText(dir);
   }

   public void setPPMSize(String size) {
      this.ppmSizeLabel.setText(size);
   }

   public void setDefaultCursor() {
      InstallUI in = (InstallUI)this.getTopLevelAncestor();
      in.setDefaultCursor();
   }

   public void updateTheVersion() {
      InstallUI unin = (InstallUI)this.getTopLevelAncestor();
      unin.updateTheVersion();
   }

   public void enableTheButton() {
      InstallUI unin = (InstallUI)this.getTopLevelAncestor();
      unin.enableTheButton();
   }

   public void updateImage(String imgPath) {
      this.animationLabel.setIcon(Utility.findImage(imgPath, this.applet, true));
   }

   public void failure() {
      InstallUI unin = (InstallUI)this.getTopLevelAncestor();
      unin.failure();
   }

   public void enableLogButton() {
      InstallUI install = (InstallUI)this.getTopLevelAncestor();
      if (install != null) {
         install.enableLogButton();
      }
   }

   public void disableLogButton() {
      InstallUI install = (InstallUI)this.getTopLevelAncestor();
      if (install != null) {
         install.disableLogButton();
      }
   }
}
