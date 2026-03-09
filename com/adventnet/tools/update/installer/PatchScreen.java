package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.viewer.DiffUtility;
import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Properties;
import java.util.Vector;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.BevelBorder;

public class PatchScreen extends JPanel implements ParameterChangeListener {
   private boolean initialized = false;
   private Applet applet = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   static BuilderResourceBundle resourceBundle = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel4 = null;
   JPanel JPanel5 = null;
   JLabel InstallLabel1 = null;
   JLabel InstallImage1 = null;
   JTextArea JLabel11 = null;
   JPanel JPanel2 = null;
   JButton diffButton = null;
   JButton viewReadme = null;
   JPanel JPanel6 = null;
   JLabel InstallLabel = null;
   JLabel InstallImage = null;
   JTextArea JLabel1 = null;
   ContextSensitiveHelpButton installHelpButton = null;
   JPanel JPanel1 = null;
   JButton browsePatch = null;
   JTextField patchPath = null;
   JSeparator JSeparator1 = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   private Common common = null;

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
      if (this.getParameter("RESOURCE_PROPERTIES") != null) {
         this.localePropertiesFileName = this.getParameter("RESOURCE_PROPERTIES");
      }

      resourceBundle = Utility.getBundle(this.localePropertiesFileName, this.getParameter("RESOURCE_LOCALE"), this.applet);
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 458, this.getPreferredSize().height + 429));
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
         this.setHelpFiles();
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
            if (input.equals("RESOURCE_PROPERTIES")) {
               value = "UpdateManagerResources";
            }

            if (input.equals("RESOURCE_LOCALE")) {
               value = "en_US";
            }
         }

         return value;
      }
   }

   public void setUpProperties() {
      try {
         this.JPanel4.setBorder(new BevelBorder(0));
      } catch (Exception var13) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JPanel4, var13);
      }

      try {
         this.InstallLabel1.setHorizontalAlignment(2);
         this.InstallLabel1.setForeground(new Color(-16777216));
         this.InstallLabel1.setHorizontalTextPosition(4);
         this.InstallLabel1.setFont(UpdateManagerUtil.getBoldFont());
         if (UpdateManagerUtil.isDeploymentToolEnabled()) {
            this.InstallLabel1.setText(resourceBundle.getString("DiffViewer/Readme"));
         } else {
            this.InstallLabel1.setText(resourceBundle.getString("Readme"));
         }
      } catch (Exception var12) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.InstallLabel1, var12);
      }

      try {
         this.InstallImage1.setHorizontalAlignment(2);
         this.InstallImage1.setFont(UpdateManagerUtil.getFont());
         this.InstallImage1.setForeground(new Color(-16777216));
         this.InstallImage1.setHorizontalTextPosition(4);
         this.InstallImage1.setVerticalTextPosition(1);
         this.InstallImage1.setVerticalAlignment(1);
      } catch (Exception var11) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.InstallImage1, var11);
      }

      this.InstallImage1.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/readme.png", this.applet, true));

      try {
         this.JLabel11.setFont(UpdateManagerUtil.getFont());
         this.JLabel11.setForeground(new Color(-16777216));
         this.JLabel11.setBackground(new Color(-3355444));
         this.JLabel11.setLineWrap(true);
         this.JLabel11.setWrapStyleWord(true);
         this.JLabel11.setEditable(false);
         if (UpdateManagerUtil.isDeploymentToolEnabled()) {
            this.JLabel11
               .setText(resourceBundle.getString("To know the details of the Service Pack(Upgrade) click on the 'DiffViewer / Show Readme' buttons."));
         } else {
            this.JLabel11.setText(resourceBundle.getString("To know more about this Service Pack (Upgrade) click on the 'Show Readme' button. "));
         }
      } catch (Exception var10) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel11, var10);
      }

      try {
         this.diffButton.setFont(UpdateManagerUtil.getFont());
         this.diffButton.setHorizontalTextPosition(4);
         this.diffButton.setText(resourceBundle.getString("DiffViewer"));
      } catch (Exception var9) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.diffButton, var9);
      }

      try {
         this.viewReadme.setFont(UpdateManagerUtil.getFont());
         this.viewReadme.setHorizontalTextPosition(4);
         this.viewReadme.setMnemonic(82);
         this.viewReadme.setText(resourceBundle.getString("Show Readme"));
      } catch (Exception var8) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.viewReadme, var8);
      }

      try {
         this.InstallLabel.setHorizontalAlignment(2);
         this.InstallLabel.setForeground(new Color(-16777216));
         this.InstallLabel.setHorizontalTextPosition(4);
         this.InstallLabel.setFont(UpdateManagerUtil.getBoldFont());
         this.InstallLabel.setText(resourceBundle.getString("Upgrade"));
      } catch (Exception var7) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.InstallLabel, var7);
      }

      try {
         this.InstallImage.setHorizontalAlignment(2);
         this.InstallImage.setFont(UpdateManagerUtil.getFont());
         this.InstallImage.setForeground(new Color(-16777216));
         this.InstallImage.setHorizontalTextPosition(4);
         this.InstallImage.setVerticalAlignment(0);
         this.InstallImage.setVerticalTextPosition(0);
      } catch (Exception var6) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.InstallImage, var6);
      }

      this.InstallImage.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/install.png", this.applet, true));

      try {
         this.JLabel1.setFont(UpdateManagerUtil.getFont());
         this.JLabel1.setForeground(new Color(-16777216));
         this.JLabel1.setBackground(new Color(-3355444));
         this.JLabel1.setLineWrap(true);
         this.JLabel1.setWrapStyleWord(true);
         this.JLabel1.setEditable(false);
         this.JLabel1
            .setText(
               resourceBundle.getString(
                  "To upgrade the product, please specify the location (path) of the corresponding service pack file (.ppm). You can also use the Browse button for selecting the file."
               )
            );
      } catch (Exception var5) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel1, var5);
      }

      try {
         this.installHelpButton.setFont(UpdateManagerUtil.getFont());
         this.installHelpButton.setHorizontalTextPosition(4);
         this.installHelpButton.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/context_help.png", this.applet, true));
         this.installHelpButton.setText(resourceBundle.getString(""));
         this.installHelpButton.setPreferredSize(new Dimension(32, 27));
         this.installHelpButton.setMaximumSize(new Dimension(32, 27));
         this.installHelpButton.setMinimumSize(new Dimension(32, 27));
      } catch (Exception var4) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installHelpButton, var4);
      }

      try {
         this.browsePatch.setFont(UpdateManagerUtil.getFont());
         this.browsePatch.setHorizontalTextPosition(4);
         this.browsePatch.setText(resourceBundle.getString("Browse"));
         this.browsePatch.setMnemonic('w');
      } catch (Exception var3) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.browsePatch, var3);
      }

      try {
         this.patchPath.setHorizontalAlignment(2);
         this.patchPath.setFont(UpdateManagerUtil.getFont());
         this.patchPath.setMinimumSize(new Dimension(4, 24));
         this.patchPath.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
         this.patchPath.setPreferredSize(new Dimension(4, 24));
      } catch (Exception var2) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.patchPath, var2);
      }

      this.viewReadme.setPreferredSize(new Dimension(this.viewReadme.getPreferredSize().width + 1, this.viewReadme.getPreferredSize().height + 1));
      if (this.patchPath.getText().equals("")) {
         this.viewReadme.setEnabled(false);
         this.diffButton.setEnabled(false);
      }
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.JPanel4 = new JPanel();
      this.JPanel5 = new JPanel();
      this.InstallLabel1 = new JLabel();
      this.InstallImage1 = new JLabel();
      this.JLabel11 = new JTextArea();
      this.JPanel2 = new JPanel();
      this.diffButton = new JButton();
      this.viewReadme = new JButton();
      this.JPanel6 = new JPanel();
      this.InstallLabel = new JLabel();
      this.InstallImage = new JLabel();
      this.JLabel1 = new JTextArea();
      this.installHelpButton = new ContextSensitiveHelpButton(
         "./com/adventnet/tools/update/installer/images/help_icon.png", "./com/adventnet/tools/update/installer/images/no_help_icon.png"
      );
      this.JPanel1 = new JPanel();
      this.browsePatch = new JButton();
      this.patchPath = new JTextField();
      this.JSeparator1 = new JSeparator();
      this.initializeParameters();
      this.installHelpButton = ContextSensitiveHelpButton.getHelpButton(
         UpdateManagerUtil.getHelpXmlFilePath(),
         UpdateManagerUtil.getHelpHtmlFilePath(),
         "./com/adventnet/tools/update/installer/images/help_icon.png",
         "./com/adventnet/tools/update/installer/images/no_help_icon.png"
      );
      this.installHelpButton.setHelpWindowSize(new Dimension(400, 75));
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(10, 10, 10, 10);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.JPanel4, this.cons);
      this.JPanel4.setLayout(new GridBagLayout());
      this.inset = new Insets(0, 5, 5, 5);
      this.setConstraints(0, 2, 1, 1, 0.1, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel4.add(this.JPanel5, this.cons);
      this.JPanel5.setLayout(new GridBagLayout());
      this.inset = new Insets(10, 10, 5, 10);
      this.setConstraints(1, 0, 2, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel5.add(this.InstallLabel1, this.cons);
      this.inset = new Insets(10, 10, 5, 10);
      this.setConstraints(0, 0, 1, 2, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel5.add(this.InstallImage1, this.cons);
      this.inset = new Insets(0, 10, 5, 10);
      this.setConstraints(1, 1, 2, 1, 0.1, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel5.add(this.JLabel11, this.cons);
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(2, 2, 1, 1, 0.0, 0.0, 13, 0, this.inset, 0, 0);
      this.JPanel5.add(this.JPanel2, this.cons);
      this.JPanel2.setLayout(new FlowLayout(1, 5, 5));
      this.JPanel2.add(this.diffButton);
      this.JPanel2.add(this.viewReadme);
      this.inset = new Insets(5, 5, 0, 5);
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel4.add(this.JPanel6, this.cons);
      this.JPanel6.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 20, 5, 5);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel6.add(this.InstallLabel, this.cons);
      this.inset = new Insets(0, 10, 5, 5);
      this.setConstraints(0, 0, 1, 2, 0.0, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel6.add(this.InstallImage, this.cons);
      this.inset = new Insets(0, 20, 5, 5);
      this.setConstraints(1, 1, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel6.add(this.JLabel1, this.cons);
      this.inset = new Insets(0, 90, 5, 0);
      this.setConstraints(2, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
      this.JPanel6.add(this.installHelpButton, this.cons);
      this.inset = new Insets(0, 5, 0, 5);
      this.setConstraints(0, 1, 1, 1, 0.1, 0.1, 10, 1, this.inset, 0, 0);
      this.JPanel4.add(this.JPanel1, this.cons);
      this.JPanel1.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(1, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
      this.JPanel1.add(this.browsePatch, this.cons);
      this.inset = new Insets(5, 40, 5, 5);
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.patchPath, this.cons);
      this.inset = new Insets(15, 5, 0, 5);
      this.setConstraints(0, 1, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.JSeparator1, this.cons);
      if (UpdateManagerUtil.isDeploymentToolEnabled()) {
         this.diffButton.setVisible(true);
      } else {
         this.diffButton.setVisible(false);
      }
   }

   public void setUpConnections() {
      PatchScreen.patchPath_viewReadme_conn patchPath_viewReadme_conn1 = new PatchScreen.patchPath_viewReadme_conn();
      this.patchPath.addInputMethodListener(patchPath_viewReadme_conn1);
      PatchScreen.viewReadme_patchPath_conn viewReadme_patchPath_conn1 = new PatchScreen.viewReadme_patchPath_conn();
      this.viewReadme.addActionListener(viewReadme_patchPath_conn1);
      PatchScreen.browsePatch_patchPath_conn browsePatch_patchPath_conn1 = new PatchScreen.browsePatch_patchPath_conn();
      this.browsePatch.addActionListener(browsePatch_patchPath_conn1);
      PatchScreen.patchPath_patchPath_conn1 patchPath_patchPath_conn11 = new PatchScreen.patchPath_patchPath_conn1();
      this.patchPath.addFocusListener(patchPath_patchPath_conn11);
      PatchScreen.diffButton_diffButton_conn diffButton_diffButton_conn1 = new PatchScreen.diffButton_diffButton_conn();
      this.diffButton.addActionListener(diffButton_diffButton_conn1);
      PatchScreen.patchPath_patchPath_conn patchPath_patchPath_conn1 = new PatchScreen.patchPath_patchPath_conn();
      this.patchPath.addKeyListener(patchPath_patchPath_conn1);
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

   public PatchScreen() {
      this.init();
   }

   public PatchScreen(Applet applet) {
      this.applet = applet;
      this.init();
   }

   private JDialog getFrame() {
      return (JDialog)this.getTopLevelAncestor();
   }

   public void readmeActionPerformed() {
      this.viewReadme.setEnabled(false);
      this.setCursor(new Cursor(3));
      String patchFile = this.patchPath.getText();
      String dirToUnzip = System.getProperty("user.dir");
      File checkFile = new File(dirToUnzip + File.separator + "patchtemp");
      ContextReadme read = new ContextReadme();
      JFrame frame = ((InstallUI)this.getFrame()).getTopFrame();
      boolean check = read.extractInfFile(dirToUnzip, patchFile, frame);
      if (check) {
         read.readTheInfFile("patchtemp" + File.separator + "inf.xml");
         String readmefilename = read.getPatchFileReadme();
         String patchVersion = read.getPatchVersion();
         read.writeReadmeFile(checkFile, readmefilename, patchFile, readmefilename);
         read.displayReadme("patchtemp" + File.separator + readmefilename, frame, patchVersion + " version");
      }

      this.setCursor(new Cursor(0));
      this.viewReadme.setEnabled(true);
   }

   public Common getCommon() {
      return this.common;
   }

   private void validateTheFile(String patchFile) {
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      String confProductName = ((InstallUI)this.getFrame()).getConfProductName();
      String confProductVersion = ((InstallUI)this.getFrame()).getConfProductVersion();
      String confSubProductName = ((InstallUI)this.getFrame()).getConfSubProductVersion();
      JFrame frame = ((InstallUI)this.getFrame()).getTopFrame();
      this.common = new Common(dirToUnzip, patchFile, true, confProductName);
      if (this.common.install(frame)) {
         this.patchPath.setText(patchFile);
         HashMap hashList = this.common.getTheCompatibleContext(confSubProductName);
         Vector conv = this.common.getTheContext();
         if (conv.contains(confSubProductName) || conv.contains("NoContext")) {
            if (hashList.isEmpty()) {
               ((InstallUI)this.getFrame()).nextButton.setText(resourceBundle.getString("Finish"));
            } else {
               ((InstallUI)this.getFrame()).nextButton.setText(resourceBundle.getString("Next"));
            }
         }

         this.viewReadme.setEnabled(true);
         this.diffButton.setEnabled(true);
         ((InstallUI)this.getFrame()).setNextButtonEnabled(true);
      } else {
         this.viewReadme.setEnabled(false);
         this.diffButton.setEnabled(false);
         ((InstallUI)this.getFrame()).setNextButtonEnabled(false);
      }

      this.setCursor(new Cursor(0));
      this.setNextFocusableComponent(((InstallUI)this.getFrame()).nextButton);
      ((InstallUI)this.getFrame()).nextButton.requestFocus();
   }

   private void setHelpFiles() {
      this.browsePatch.setName("PatchScreen_Browse_Button");
      this.viewReadme.setName("PatchScreen_Readme_Button");
      this.patchPath.setName("PatchScreen_TextField_Button");
   }

   public void diffViewerActionPerformed() {
      this.diffButton.setEnabled(false);
      this.setCursor(new Cursor(3));
      String patchFile = this.patchPath.getText();
      String dirToUnzip = System.getProperty("user.dir");
      String confProductName = ((InstallUI)this.getFrame()).getConfProductName();
      String confProductVersion = ((InstallUI)this.getFrame()).getConfProductVersion();
      String confSubProductName = ((InstallUI)this.getFrame()).getConfSubProductVersion();
      JFrame frame = ((InstallUI)this.getFrame()).getTopFrame();
      new DiffUtility(frame, confProductName, confProductVersion, confSubProductName, patchFile);
      this.setCursor(new Cursor(0));
      this.diffButton.setEnabled(true);
   }

   class browsePatch_patchPath_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         PatchScreen.this.browsePatch.setEnabled(false);
         PatchScreen.this.setCursor(new Cursor(3));
         JFileChooser fileChooser = new JFileChooser();
         fileChooser.setCurrentDirectory(new File(System.getProperty("user.dir")));
         fileChooser.setFileSelectionMode(0);
         fileChooser.setDialogTitle(PatchScreen.resourceBundle.getString("Select a File"));
         fileChooser.removeChoosableFileFilter(fileChooser.getFileFilter());
         fileChooser.addChoosableFileFilter(new PatchFilter("ppm"));
         int fileChoosen = fileChooser.showOpenDialog(PatchScreen.this.getFrame());
         PatchScreen.this.browsePatch.setEnabled(true);
         if (fileChoosen != 0) {
            PatchScreen.this.setCursor(new Cursor(0));
         } else {
            File selFile = fileChooser.getSelectedFile();
            if (!selFile.exists()) {
               JOptionPane.showMessageDialog(
                  PatchScreen.this.getFrame(),
                  PatchScreen.resourceBundle.getString("The file that you have specified doesnot exist."),
                  PatchScreen.resourceBundle.getString("Error"),
                  2
               );
               PatchScreen.this.setCursor(new Cursor(0));
            } else {
               final String patchFile = selFile.getAbsolutePath().trim();
               new Thread(new Runnable() {
                  @Override
                  public void run() {
                     PatchScreen.this.validateTheFile(patchFile);
                  }
               }, "BrowseThread").start();
            }
         }
      }
   }

   class diffButton_diffButton_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         new Thread(new Runnable() {
            @Override
            public void run() {
               PatchScreen.this.diffViewerActionPerformed();
            }
         }, "DiffViewerThread").start();
      }
   }

   class patchPath_patchPath_conn extends KeyAdapter implements Serializable {
      @Override
      public void keyReleased(KeyEvent arg0) {
         final String patchFile = PatchScreen.this.patchPath.getText().trim();
         if (patchFile.equals("")) {
            PatchScreen.this.viewReadme.setEnabled(false);
            PatchScreen.this.diffButton.setEnabled(false);
            ((InstallUI)PatchScreen.this.getFrame()).setNextButtonEnabled(false);
         } else if (arg0.getKeyCode() == 10) {
            new Thread(new Runnable() {
               @Override
               public void run() {
                  PatchScreen.this.validateTheFile(patchFile);
               }
            }, "EnterBrowseThread").start();
         } else if (arg0.getKeyCode() == 9) {
            new Thread(new Runnable() {
               @Override
               public void run() {
                  PatchScreen.this.validateTheFile(patchFile);
               }
            }, "TabBrowseThread").start();
         } else {
            PatchScreen.this.viewReadme.setEnabled(false);
            PatchScreen.this.diffButton.setEnabled(false);
            ((InstallUI)PatchScreen.this.getFrame()).setNextButtonEnabled(false);
         }
      }
   }

   class patchPath_patchPath_conn1 extends FocusAdapter implements Serializable {
      @Override
      public void focusLost(FocusEvent arg0) {
      }
   }

   class patchPath_viewReadme_conn implements InputMethodListener, Serializable {
      @Override
      public void inputMethodTextChanged(InputMethodEvent arg0) {
         if (PatchScreen.this.patchPath.getText().equals("")) {
            PatchScreen.this.viewReadme.setEnabled(false);
            PatchScreen.this.diffButton.setEnabled(false);
            ((InstallUI)PatchScreen.this.getFrame()).setNextButtonEnabled(false);
         } else {
            PatchScreen.this.viewReadme.setEnabled(true);
            PatchScreen.this.diffButton.setEnabled(true);
            ((InstallUI)PatchScreen.this.getFrame()).setNextButtonEnabled(true);
         }
      }

      @Override
      public void caretPositionChanged(InputMethodEvent arg0) {
      }
   }

   class viewReadme_patchPath_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         new Thread(new Runnable() {
            @Override
            public void run() {
               PatchScreen.this.readmeActionPerformed();
            }
         }, "MainReadmeThread").start();
      }
   }
}
