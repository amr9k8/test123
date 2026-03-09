package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import com.adventnet.tools.update.viewer.DiffUtility;
import com.zoho.tools.CertificateUtil;
import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.UIManager;
import javax.swing.border.BevelBorder;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.event.HyperlinkEvent.EventType;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

public class UpdateManagerUI extends JFrame implements ParameterChangeListener, HyperlinkListener {
   private static final Color DEFAULT_BACKGROUND_COLOR = UIManager.getColor("Panel.background");
   private static Logger out = Logger.getLogger(UpdateManagerUI.class.getName());
   private boolean initialized = false;
   private Applet applet = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   static BuilderResourceBundle resourceBundle = null;
   private static final String[] PARAM = new String[]{"RESOURCE_PROPERTIES", "RESOURCE_LOCALE"};
   private boolean running = false;
   JPanel topPanel = null;
   JPanel appButtonsPanel = null;
   JPanel optionsPanel = null;
   JButton exitButton = null;
   JButton mainHelpButton = null;
   JSeparator separator1 = null;
   JSeparator separator2 = null;
   JPanel installPanel = null;
   JPanel installCenterPanel = null;
   JPanel installBottomPanel = null;
   JLabel installIconLabel = null;
   JLabel installLabel = null;
   JTextArea installDescriptionLabel = null;
   JButton browsePatchButton = null;
   JButton previewButton = null;
   JButton importCertButton = new JButton();
   JButton readmeButton = null;
   JButton installButton = null;
   JTextField patchPath = null;
   ContextSensitiveHelpButton helpButton = null;
   JPanel installedServicePackTopPanel = null;
   JPanel installedServicePackPanel = null;
   JPanel installedServicePackBottomPanel = null;
   JLabel installedServicePackIconLabel = null;
   JLabel installedServicePackLabel = null;
   JTextArea installedServicePackDescriptionLabel = null;
   JButton uninstallButton = null;
   JButton detailsButton = null;
   JScrollPane installedServicePackPane = null;
   JList<String> installedServicePackList = null;
   DefaultListModel<String> defaultListModel1 = null;
   private static ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   private String confProductName = null;
   private String confSubProductName = null;
   private boolean standaloneBoolean = false;
   private ReadmeUI readUI = null;
   private List<String> fpackList = null;
   private Common common = null;
   private boolean innerCheckBoxEnabled = false;
   private int checkBoxCount = 0;
   private CardPanel cardPanel = null;
   private static final Insets LAYOUT_INSETS = new Insets(10, 10, 10, 10);
   private static final Insets PANEL_INSETS = new Insets(0, 5, 0, 5);
   private static final Insets ICON_INSETS = new Insets(5, 5, 5, 5);
   private static final Insets LABEL_INSETS = new Insets(5, 10, 5, 5);
   private static final Insets INPUT_INSETS = new Insets(5, 4, 5, 5);
   private static final Insets INLINE_BUTTON_INSETS = new Insets(5, 10, 5, 5);
   private static final Insets ZERO_INSETS = new Insets(0, 0, 0, 0);

   public static void main(String[] args) {
      po = new ParameterObject(PARAM, args);
      Utility.parseAndSetParameters(PARAM, args);
      UpdateManagerUI frame = new UpdateManagerUI();
      frame.setVisible(true);
      frame.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent evt) {
            System.exit(0);
         }
      });
   }

   @Override
   public void setVisible(boolean bl) {
      if (bl) {
         this.init();
         this.start();
      } else {
         this.stop();
      }

      super.setVisible(bl);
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

   public void init() {
      if (this.getParameter("RESOURCE_PROPERTIES") != null) {
         this.localePropertiesFileName = this.getParameter("RESOURCE_PROPERTIES");
      }

      resourceBundle = CommonUtil.getResourceBundle();
      if (this.initialized) {
         this.setUpProperties();
      } else {
         this.setSize(this.getPreferredSize().width + 476, this.getPreferredSize().height + 770);
         this.setTitle(resourceBundle.getString("Update Manager"));
         Container container = this.getContentPane();
         container.setLayout(new BorderLayout());

         try {
            this.initVariables();
            this.setUpGUI(container);
            this.setUpProperties();
            this.setUpConnections();
         } catch (Exception var3) {
            this.showStatus(resourceBundle.getString("Error in init method"), var3);
         }

         this.initialized = true;
         this.getVersionInfo();
         this.setHelpFiles();
         this.closingOperation();
      }
   }

   public String getParameter(String input) {
      if (po != null && po.getParameter(input) != null) {
         return (String)po.getParameter(input);
      } else {
         String value;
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
      this.setIconImage(Utility.findImage("./com/adventnet/tools/update/installer/images/update_manager_icon.png", this.applet, true).getImage());
      Dimension dimension = new Dimension(500, 600);
      this.setSize(dimension);
      this.setMinimumSize(dimension);
      Path umScriptUpgrade = Paths.get("");
      XmlData infXmlData = UpdateManagerUtil.getXmlData();
      if (infXmlData != null) {
         umScriptUpgrade = Paths.get(
            UpdateManagerUtil.getHomeDirectory(),
            "Patch",
            infXmlData.getPatchVersion(),
            UpdateManager.getSubProductName(UpdateManager.getUpdateConfPath()),
            "PreInstall",
            "upgradeUMScripts.st"
         );
      }

      if (!UpdateManager.isInvokedForAutoApplyOfPatches()
         || UpdateManager.getSuccessfullyAppliedPatchesCount() == 0
         || Files.exists(umScriptUpgrade)
         || UpdateManager.getAlreadyCompletedPrePostClassName() != null) {
         Assorted.positionTheWindow(this, "Center");
      }

      this.setResizable(true);

      try {
         this.exitButton.setFont(UpdateManagerUtil.getFont());
         this.exitButton.setHorizontalTextPosition(4);
         this.exitButton.setText(CommonUtil.getString(MessageConstants.EXIT));
         this.exitButton.setMnemonic('x');
      } catch (Exception var23) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.exitButton, var23);
      }

      try {
         this.mainHelpButton.setFont(UpdateManagerUtil.getFont());
         this.mainHelpButton.setHorizontalTextPosition(4);
         this.mainHelpButton.setText(CommonUtil.getString(MessageConstants.HELP));
         this.mainHelpButton.setMnemonic('H');
      } catch (Exception var22) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.mainHelpButton, var22);
      }

      try {
         this.optionsPanel.setBorder(new BevelBorder(0));
      } catch (Exception var21) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.optionsPanel, var21);
      }

      try {
         this.uninstallButton.setFont(UpdateManagerUtil.getFont());
         this.uninstallButton.setHorizontalTextPosition(4);
         this.uninstallButton.setMnemonic(85);
         this.uninstallButton.setText(CommonUtil.getString(MessageConstants.UNINSTALL));
         this.uninstallButton.setEnabled(false);
      } catch (Exception var20) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.uninstallButton, var20);
      }

      try {
         this.detailsButton.setFont(UpdateManagerUtil.getFont());
         this.detailsButton.setHorizontalTextPosition(4);
         this.detailsButton.setMnemonic(68);
         this.detailsButton.setEnabled(false);
         this.detailsButton.setText(CommonUtil.getString(MessageConstants.DETAILS));
      } catch (Exception var19) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.detailsButton, var19);
      }

      try {
         this.installedServicePackLabel.setHorizontalAlignment(2);
         this.installedServicePackLabel.setForeground(new Color(-16777216));
         this.installedServicePackLabel.setHorizontalTextPosition(4);
         this.installedServicePackLabel.setFont(UpdateManagerUtil.getBoldFont());
         this.installedServicePackLabel.setText(CommonUtil.getString(MessageConstants.SERVICE_PACK_LIST).toUpperCase());
      } catch (Exception var18) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installedServicePackLabel, var18);
      }

      try {
         this.installedServicePackDescriptionLabel.setForeground(new Color(-16777216));
         this.installedServicePackDescriptionLabel.setBackground(DEFAULT_BACKGROUND_COLOR);
         this.installedServicePackDescriptionLabel.setLineWrap(true);
         this.installedServicePackDescriptionLabel.setWrapStyleWord(true);
         this.installedServicePackDescriptionLabel.setEditable(false);
         this.installedServicePackDescriptionLabel.setText(CommonUtil.getString(MessageConstants.SERVICE_PACK_LIST_DESCRIPTION));
      } catch (Exception var17) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installedServicePackDescriptionLabel, var17);
      }

      this.installedServicePackDescriptionLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.installedServicePackIconLabel.setHorizontalAlignment(2);
         this.installedServicePackIconLabel.setFont(UpdateManagerUtil.getFont());
         this.installedServicePackIconLabel.setForeground(new Color(-16777216));
         this.installedServicePackIconLabel.setHorizontalTextPosition(4);
      } catch (Exception var16) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installedServicePackIconLabel, var16);
      }

      this.installedServicePackIconLabel.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/uninstall.png", this.applet, true));

      try {
         this.installedServicePackList.setBorder(new BevelBorder(1));
         this.installedServicePackList.setModel(this.defaultListModel1);
         this.installedServicePackList.setSelectionMode(0);
         this.installedServicePackList.setSelectedIndex(-1);
      } catch (Exception var15) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installedServicePackList, var15);
      }

      try {
         this.installLabel.setHorizontalAlignment(2);
         this.installLabel.setForeground(Color.BLACK);
         this.installLabel.setHorizontalTextPosition(4);
         this.installLabel.setText(CommonUtil.getString(MessageConstants.INSTALL).toUpperCase());
         this.installLabel.setFont(UpdateManagerUtil.getBoldFont());
      } catch (Exception var14) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installLabel, var14);
      }

      try {
         this.installIconLabel.setHorizontalAlignment(2);
         this.installIconLabel.setFont(UpdateManagerUtil.getFont());
         this.installIconLabel.setForeground(new Color(-16777216));
         this.installIconLabel.setHorizontalTextPosition(4);
         this.installIconLabel.setVerticalTextPosition(0);
         this.installIconLabel.setVerticalAlignment(0);
      } catch (Exception var13) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installIconLabel, var13);
      }

      this.installIconLabel.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/install.png", this.applet, true));

      try {
         this.installDescriptionLabel.setFont(UpdateManagerUtil.getFont());
         this.installDescriptionLabel.setForeground(new Color(-16777216));
         this.installDescriptionLabel.setBackground(DEFAULT_BACKGROUND_COLOR);
         this.installDescriptionLabel.setLineWrap(true);
         this.installDescriptionLabel.setWrapStyleWord(true);
         this.installDescriptionLabel.setEditable(false);
         this.installDescriptionLabel.setText(CommonUtil.getString(MessageConstants.INSTALL_DESCRIPTION));
      } catch (Exception var12) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installDescriptionLabel, var12);
      }

      try {
         this.helpButton.setFont(UpdateManagerUtil.getFont());
         this.helpButton.setHorizontalTextPosition(4);
         this.helpButton.setPreferredSize(new Dimension(32, 27));
         this.helpButton.setMinimumSize(new Dimension(32, 27));
         this.helpButton.setMaximumSize(new Dimension(32, 27));
         this.helpButton
            .setIcon(Utility.getResizedIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/context_help.png", this.applet, true), 16, 16));
         this.helpButton.setText(resourceBundle.getString(""));
         this.helpButton.setBorderPainted(false);
         this.helpButton.setToolTipText("Help");
         this.helpButton.setFocusable(false);
      } catch (Exception var11) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.helpButton, var11);
      }

      try {
         this.previewButton.setFont(new Font("SansSerif", 0, 12));
         this.previewButton.setHorizontalTextPosition(4);
         this.previewButton.setText(resourceBundle.getString("Preview"));
      } catch (Exception var10) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.previewButton, var10);
      }

      try {
         this.importCertButton.setFont(new Font("SansSerif", 0, 12));
         this.importCertButton.setHorizontalTextPosition(4);
         this.importCertButton.setText(CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE));
      } catch (Exception var9) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.importCertButton, var9);
      }

      try {
         this.readmeButton.setFont(new Font("SansSerif", 0, 12));
         this.readmeButton.setHorizontalTextPosition(4);
         this.readmeButton.setText(CommonUtil.getString(MessageConstants.README));
      } catch (Exception var8) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.readmeButton, var8);
      }

      try {
         this.installButton.setFont(new Font("SansSerif", 0, 12));
         this.installButton.setHorizontalTextPosition(4);
         this.installButton.setText(CommonUtil.getString(MessageConstants.INSTALL));
      } catch (Exception var7) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.installButton, var7);
      }

      try {
         this.browsePatchButton.setFont(new Font("SansSerif", 0, 12));
         this.browsePatchButton.setHorizontalTextPosition(4);
         this.browsePatchButton.setText(CommonUtil.getString(MessageConstants.BROWSE));
         this.browsePatchButton.setMnemonic('w');
      } catch (Exception var6) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.browsePatchButton, var6);
      }

      try {
         this.patchPath.setHorizontalAlignment(2);
         this.patchPath.setFont(new Font("SansSerif", 0, 12));
         this.patchPath.setMinimumSize(new Dimension(4, 24));
         this.patchPath.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
         this.patchPath.setPreferredSize(new Dimension(4, 24));
      } catch (Exception var5) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.patchPath, var5);
      }

      this.detailsButton.setPreferredSize(new Dimension(this.detailsButton.getPreferredSize().width + 14, this.detailsButton.getPreferredSize().height + 1));
      this.uninstallButton
         .setPreferredSize(new Dimension(this.uninstallButton.getPreferredSize().width + 3, this.uninstallButton.getPreferredSize().height + 1));
      this.mainHelpButton.setPreferredSize(new Dimension(this.mainHelpButton.getPreferredSize().width + 27, this.mainHelpButton.getPreferredSize().height + 1));
      this.exitButton.setPreferredSize(new Dimension(this.exitButton.getPreferredSize().width + 34, this.exitButton.getPreferredSize().height + 1));
      if (this.patchPath.getText().equals("")) {
         this.readmeButton.setEnabled(false);
         this.previewButton.setEnabled(false);
         this.installButton.setEnabled(false);
      }
   }

   public void initVariables() {
      this.topPanel = new JPanel();
      this.appButtonsPanel = new JPanel();
      this.exitButton = new JButton();
      this.mainHelpButton = new JButton();
      this.optionsPanel = new JPanel();
      this.separator1 = new JSeparator();
      this.installedServicePackPanel = new JPanel();
      this.installedServicePackBottomPanel = new JPanel();
      this.uninstallButton = new JButton();
      this.detailsButton = new JButton();
      this.installedServicePackTopPanel = new JPanel();
      this.installedServicePackLabel = new JLabel();
      this.installedServicePackDescriptionLabel = new JTextArea();
      this.installedServicePackIconLabel = new JLabel();
      this.installedServicePackPane = new JScrollPane();
      this.installedServicePackList = new JList<>();
      this.installPanel = new JPanel();
      this.installLabel = new JLabel();
      this.installIconLabel = new JLabel();
      this.installDescriptionLabel = new JTextArea();
      this.separator2 = new JSeparator();
      this.installCenterPanel = new JPanel();
      this.installBottomPanel = new JPanel();
      this.browsePatchButton = new JButton();
      this.patchPath = new JTextField();
      this.previewButton = new JButton();
      this.readmeButton = new JButton();
      this.installButton = new JButton();
      this.helpButton = new ContextSensitiveHelpButton(
         "./com/adventnet/tools/update/installer/images/help_icon.png", "./com/adventnet/tools/update/installer/images/no_help_icon.png"
      );
      this.defaultListModel1 = new DefaultListModel<>();
      this.initializeParameters();
      this.installedServicePackList.setCellRenderer(new UpdateManagerUI.MyCellRenderer());
      this.helpButton = ContextSensitiveHelpButton.getHelpButton(
         UpdateManagerUtil.getHelpXmlFilePath(),
         UpdateManagerUtil.getHelpHtmlFilePath(),
         "./com/adventnet/tools/update/installer/images/help_icon.png",
         "./com/adventnet/tools/update/installer/images/no_help_icon.png"
      );
      this.helpButton.setHelpWindowSize(new Dimension(400, 75));
   }

   private void initInstall() {
      this.installPanel.setLayout(new GridBagLayout());
      this.setConstraints(2, 0, 1, 1, 0.0, 0.0, 10, 0, ZERO_INSETS, 0, 0);
      this.installPanel.add(this.importCertButton, this.cons);
      this.setConstraints(3, 0, 1, 1, 0.0, 0.0, 10, 0, ZERO_INSETS, 0, 0);
      if (UpdateManagerUtil.getHelpXmlFilePath() != null
         && !UpdateManagerUtil.getHelpXmlFilePath().trim().isEmpty()
         && new File(UpdateManagerUtil.getHelpXmlFilePath()).exists()) {
         this.installPanel.add(this.helpButton, this.cons);
      }

      this.setConstraints(0, 1, 1, 2, 0.0, 0.0, 10, 1, ICON_INSETS, 0, 0);
      this.installPanel.add(this.installIconLabel, this.cons);
      this.setConstraints(1, 1, 1, 1, 0.1, 0.0, 10, 2, LABEL_INSETS, 0, 0);
      this.installPanel.add(this.installLabel, this.cons);
      this.setConstraints(1, 2, 2, 1, 0.0, 0.0, 10, 2, LABEL_INSETS, 0, 0);
      this.installPanel.add(this.installDescriptionLabel, this.cons);
      this.setConstraints(1, 3, 0, 1, 0.0, 0.0, 10, 2, ZERO_INSETS, 0, 0);
      this.installPanel.add(this.installCenterPanel, this.cons);
      this.setConstraints(0, 4, 0, 1, 0.0, 0.0, 10, 2, PANEL_INSETS, 0, 0);
      this.installPanel.add(this.installBottomPanel, this.cons);
      this.installCenterPanel.setLayout(new GridBagLayout());
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 10, 2, INPUT_INSETS, 0, 0);
      this.installCenterPanel.add(this.patchPath, this.cons);
      this.setConstraints(1, 0, 1, 1, 0.0, 0.0, 10, 0, INLINE_BUTTON_INSETS, 0, 0);
      this.installCenterPanel.add(this.browsePatchButton, this.cons);
      this.installBottomPanel.setLayout(new FlowLayout(2, 5, 5));
      this.installBottomPanel.add(this.previewButton);
      this.installBottomPanel.add(this.readmeButton);
      this.installBottomPanel.add(this.installButton);
   }

   private void initInstalledSP() {
      this.installedServicePackTopPanel.setLayout(new GridBagLayout());
      this.setConstraints(0, 0, 1, 2, 0.0, 0.0, 10, 1, ICON_INSETS, 0, 0);
      this.installedServicePackTopPanel.add(this.installedServicePackIconLabel, this.cons);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, LABEL_INSETS, 0, 0);
      this.installedServicePackTopPanel.add(this.installedServicePackLabel, this.cons);
      this.setConstraints(1, 1, 1, 1, 0.0, 0.0, 10, 2, LABEL_INSETS, 0, 0);
      this.installedServicePackTopPanel.add(this.installedServicePackDescriptionLabel, this.cons);
      this.installedServicePackPane.getViewport().add(this.installedServicePackList);
      this.installedServicePackBottomPanel.setLayout(new FlowLayout(2, 5, 5));
      this.installedServicePackBottomPanel.add(this.uninstallButton);
      this.installedServicePackBottomPanel.add(this.detailsButton);
      this.installedServicePackPanel.setLayout(new GridBagLayout());
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 10, 2, PANEL_INSETS, 0, 0);
      this.installedServicePackPanel.add(this.installedServicePackTopPanel, this.cons);
      this.setConstraints(0, 1, 1, 1, 0.2, 0.1, 10, 1, ICON_INSETS, 0, 0);
      this.installedServicePackPanel.add(this.installedServicePackPane, this.cons);
      this.setConstraints(0, 2, 1, 1, 0.0, 0.0, 10, 1, PANEL_INSETS, 0, 0);
      this.installedServicePackPanel.add(this.installedServicePackBottomPanel, this.cons);
   }

   public void setUpGUI(Container container) {
      this.initInstall();
      this.initInstalledSP();
      container.add(this.topPanel, "Center");
      this.topPanel.setLayout(new GridBagLayout());
      this.optionsPanel.setLayout(new GridBagLayout());
      this.setConstraints(0, 1, 1, 1, 0.1, 0.0, 10, 1, LAYOUT_INSETS, 0, 0);
      this.optionsPanel.add(this.installPanel, this.cons);
      this.setConstraints(0, 2, 1, 1, 0.1, 0.01, 10, 1, ICON_INSETS, 0, 0);
      this.optionsPanel.add(this.separator1, this.cons);
      this.setConstraints(0, 5, 1, 1, 0.4, 0.2, 10, 1, LAYOUT_INSETS, 0, 0);
      this.optionsPanel.add(this.installedServicePackPanel, this.cons);
      this.appButtonsPanel.setLayout(new FlowLayout(2, 5, 5));
      this.appButtonsPanel.add(this.exitButton);
      this.appButtonsPanel.add(this.mainHelpButton);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, LAYOUT_INSETS, 0, 0);
      this.topPanel.add(this.optionsPanel, this.cons);
      this.setConstraints(0, 1, 1, 1, 0.1, 0.0, 10, 2, PANEL_INSETS, 0, 0);
      this.topPanel.add(this.appButtonsPanel, this.cons);
      this.previewButton.setVisible(UpdateManagerUtil.isDeploymentToolEnabled());
   }

   public void setUpConnections() {
      this.importCertButton.addActionListener(new UpdateManagerUI.ImportCertificateButtonAction());
      this.patchPath.addKeyListener(new UpdateManagerUI.PatchPathAction());
      this.browsePatchButton.addActionListener(new UpdateManagerUI.BrowsePatchButtonAction());
      this.installButton.addActionListener(new UpdateManagerUI.InstallButtonAction());
      this.installedServicePackList.addMouseListener(new UpdateManagerUI.InstalledServicePackMouseAction());
      this.installedServicePackList.addListSelectionListener(new UpdateManagerUI.InstalledServicePackListAction());
      this.uninstallButton.addActionListener(new UpdateManagerUI.UninstallButtonAction());
      this.detailsButton.addActionListener(new UpdateManagerUI.DetailsButtonAction());
      this.readmeButton.addActionListener(new UpdateManagerUI.ReadMeButtonAction());
      UpdateManagerUI.diffButton_diffButton_conn diffButton_diffButton_conn1 = new UpdateManagerUI.diffButton_diffButton_conn();
      this.previewButton.addActionListener(diffButton_diffButton_conn1);
      this.mainHelpButton.addActionListener(new UpdateManagerUI.MainHelpButtonAction());
      this.exitButton.addActionListener(new UpdateManagerUI.ExitButtonAction());
      this.addWindowListener(new UpdateManagerUI.UpdateManagerUIWindowAdapter());
   }

   public void showStatus(String message) {
      System.out.println("Internal Error :" + message);
   }

   public void showStatus(String message, Exception ex) {
      System.out.println("Internal Error :" + message);
      ex.printStackTrace();
   }

   public void setProperties(Properties props) {
      if (po != null) {
         po.setParameters(props);
      }
   }

   @Override
   public void setParameterObject(ParameterObject paramObj) {
      po = paramObj;
   }

   private void initializeParameters() {
      if (po != null) {
         po.addParameterChangeListener(this);
      }
   }

   @Override
   public void destroy() {
      if (po != null) {
         po.removeParameterChangeListener(this);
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

   public UpdateManagerUI() {
      this.pack();
   }

   public UpdateManagerUI(Applet applet) {
      this.applet = applet;
      this.pack();
   }

   private JFrame getFrame() {
      return this;
   }

   public UpdateManagerUI(String confProductName, String confSubProductName, boolean standaloneBoolean) {
      UpdateManagerUtil.loadUIManager();
      this.confProductName = confProductName;
      this.confSubProductName = confSubProductName;
      this.standaloneBoolean = standaloneBoolean;
      this.pack();
   }

   public void getVersionInfo() {
      String installDir = UpdateManagerUtil.getHomeDirectory();
      String specsPath = installDir + File.separator + "Patch" + File.separator + "specs.xml";
      File specFile = new File(specsPath);
      DefaultListModel<String> dlm = (DefaultListModel<String>)this.installedServicePackList.getModel();
      dlm.clear();
      this.fpackList = new ArrayList<>();
      if (specFile.isFile()) {
         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         if (vProfile.getRootElement() == null) {
            throw new RuntimeException("\"" + specFile.getAbsolutePath() + "\" which holds already applied patch details is Empty.");
         }

         String[] versionArray = vProfile.getAllVersions();
         if (versionArray != null) {
            int size = versionArray.length;

            for (int i = size; i > 0; i--) {
               String version = versionArray[i - 1];
               String desc = vProfile.getTheAdditionalDetail(version, "Description");
               String displayName = vProfile.getTheAdditionalDetail(version, "DisplayName");
               if (displayName == null || displayName.trim().equals("")) {
                  displayName = version;
               }

               String disp = displayName + " [" + desc.trim() + "]";
               String type = vProfile.getTheAdditionalDetail(version, "Type");
               if (type == null || type.trim().equals("")) {
                  type = "SP";
               }

               if (type.equals("FP")) {
                  this.fpackList.add(disp);
               }

               dlm.addElement(disp);
            }
         } else {
            this.uninstallButton.setEnabled(false);
            this.detailsButton.setEnabled(false);
         }

         if (!dlm.isEmpty()) {
            this.installedServicePackList.setSelectedIndex(0);
         }

         this.installedServicePackList.repaint();
         this.installedServicePackList.revalidate();
      } else {
         this.uninstallButton.setEnabled(false);
         this.detailsButton.setEnabled(false);
      }
   }

   private void uninstallActionPerformed() {
      int selected = this.installedServicePackList.getSelectedIndex();
      int count = ((DefaultListModel)this.installedServicePackList.getModel()).size();
      if (count == 0) {
         JOptionPane.showMessageDialog(this.getFrame(), resourceBundle.getString("No Service Pack is installed"), resourceBundle.getString("Information"), 1);
      } else {
         if (selected != -1) {
            this.setCursor(new Cursor(3));
            String selectedVer = ((DefaultListModel)this.installedServicePackList.getModel()).get(selected);
            ArrayList<String> list = UpdateManagerUtil.getTheListToUninstall(selectedVer, selected, true, this.getFrame(), true, true);
            if (list == null) {
               this.setCursor(new Cursor(0));
               return;
            }

            UninstallUI uninstall = new UninstallUI(
               this.getFrame(), list, this.confProductName, UpdateManager.getProductVersion(UpdateManager.getUpdateConfPath()), this.confSubProductName
            );
            uninstall.setModal(true);
            uninstall.setVisible(true);
            this.setCursor(new Cursor(0));
         } else {
            JOptionPane.showMessageDialog(
               this.getFrame(), resourceBundle.getString("Select a version to uninstall"), resourceBundle.getString("Information"), 1
            );
         }
      }
   }

   private void detailsActionPerformed() {
      this.detailsButton.setEnabled(false);
      this.setCursor(new Cursor(3));
      int count = ((DefaultListModel)this.installedServicePackList.getModel()).size();
      if (count == 0) {
         this.setCursor(new Cursor(0));
      } else {
         String selectedVer = this.installedServicePackList.getSelectedValue();
         String selec = selectedVer.substring(0, selectedVer.indexOf(" "));
         String selected = UpdateManagerUtil.getOriginalVersion(selec);
         int selectedIndex = this.installedServicePackList.getSelectedIndex();
         if (selected != null && selectedIndex != -1) {
            String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
            ContextReadme read = new ContextReadme();
            String path = dirToUnzip + File.separator + "Patch" + File.separator + selected + File.separator;
            read.readTheInfFile(path + "inf.xml");
            String readmeFileUrl = read.getPatchFileReadme();
            int readMeType = read.getReadMeType();
            this.detailsButton.setCursor(new Cursor(3));
            String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
            VersionProfile verProfile = VersionProfile.getInstance();
            verProfile.readDocument(specsFile, false, false);
            if (verProfile.getRootElement() == null) {
               throw new RuntimeException("\"" + specsFile + "\" which holds already applied patch details is Empty.");
            }

            String desc = verProfile.getTheAdditionalDetail(selected, "Description");
            String date = verProfile.getTheAdditionalDetail(selected, "Date");
            String size = verProfile.getTheAdditionalDetail(selected, "Size");
            String patchName = verProfile.getTheAdditionalDetail(selected, "PatchName");
            String readme = read.getPatchFileReadme();
            String readmePath = path + readme;
            XmlData infXmlData = UpdateManagerUtil.getXmlData(Paths.get(path, "inf.xml"));
            if (infXmlData.getReadMe() != null && !infXmlData.getReadMe().isEmpty()) {
               Properties props = UpdateManagerUtil.getReadmeProps(infXmlData);
               String location = infXmlData.getReadMe(
                  props.getProperty("productVersion"),
                  Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", infXmlData.getPatchVersion()),
                  "language:" + props.getProperty("language"),
                  "edition:" + props.getProperty("edition")
               );
               if (!location.startsWith("http://") && !location.startsWith("https://") && !location.startsWith("file://")) {
                  readmePath = location;
                  readMeType = 1;
               } else {
                  readmeFileUrl = location;
                  readMeType = 3;
               }
            }

            if (readMeType == 1) {
               String patchVersion = read.getPatchVersion();
               this.readUI = new ReadmeUI();
               this.readUI
                  .setReadmeTitle(
                     resourceBundle.getString("The Readme for Service Pack ") + " " + patchVersion + " " + resourceBundle.getString("is shown below")
                  );

               try {
                  URL url = new URL("file", "localhost", readmePath);
                  this.readUI.editor.addHyperlinkListener(this);
                  this.readUI.editor.setPage(url);
               } catch (Exception var28) {
                  var28.printStackTrace();
               }
            }

            String[] contextArray = verProfile.getTheContext(selected);
            int arrayLength = contextArray.length;
            StringBuffer appendLogs = new StringBuffer();
            appendLogs.append(selected + " \n\n");

            for (int k = 0; k < arrayLength; k++) {
               String con = contextArray[k];
               String logName = null;
               if (con.equals("NoContext")) {
                  logName = selected + "log.txt";
                  File noContextLogFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "logs" + File.separator + logName);
                  StringBuffer append = read.getTheLogs(noContextLogFile);
                  if (append != null) {
                     appendLogs.append(append.toString());
                  }
                  break;
               }

               logName = selected + con + "log.txt";
               File noContextLogFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "logs" + File.separator + logName);
               StringBuffer append = read.getTheLogs(noContextLogFile);
               if (append != null) {
                  appendLogs.append(con + " context \n\n");
                  appendLogs.append(append.toString());
                  appendLogs.append("---------------------------------------------------------------------------------------------------\n\n");
               }
            }

            PatchDetails patchDescription = new PatchDetails(this.getFrame());
            patchDescription.setDialogTitle(selec + " " + resourceBundle.getString("version details"));
            patchDescription.init();
            if (appendLogs != null) {
               patchDescription.logsTextArea.append(appendLogs.toString());
            }

            if (readMeType == 1) {
               patchDescription.tabbedPane.addTab(resourceBundle.getString("Readme"), this.readUI);
            } else {
               patchDescription.setPatchReadMeUrl(readmeFileUrl);
               patchDescription.JLabel8.setText(resourceBundle.getString("Readme:"));
               patchDescription.readMeLable
                  .setText(
                     "<html><a href=\"\">"
                        + this.breakReadMeUrl(this.getReadMeUrlToDisplay(readmeFileUrl, readMeType, "Patch" + File.separator + selected + File.separator))
                        + "</a></html>"
                  );
               patchDescription.readMeLable.setCursor(new Cursor(12));
               this.readMeMouseCLick(patchDescription.readMeLable, readmeFileUrl, readMeType, "Patch" + File.separator + selected + File.separator);
            }

            patchDescription.patchNameLabel.setText(patchName);
            patchDescription.descLabel.setText(desc);
            patchDescription.dateLabel.setText(date);
            String patchSize = UpdateManagerUtil.getSizeString(Long.parseLong(size));
            patchDescription.sizeLabel.setText(patchSize);
            patchDescription.setModal(true);
            patchDescription.showCornered();
            this.detailsButton.setCursor(new Cursor(0));
         } else {
            JOptionPane.showMessageDialog(
               this.getFrame(), resourceBundle.getString("Select a version to view its details"), resourceBundle.getString("Information"), 1
            );
         }

         this.detailsButton.setEnabled(true);
         this.setCursor(new Cursor(0));
      }
   }

   private void setHelpFiles() {
      this.installButton.setName("UpdateManagerUI_Install_Button");
      this.uninstallButton.setName("UpdateManagerUI_Uninstall_Button");
      this.detailsButton.setName("UpdateManagerUI_Details_Button");
      this.importCertButton.setName("UpdateManagerUI_ImportCert_Button");
      this.browsePatchButton.setName("UpdateManagerUI_Browse_Button");
   }

   public void closingOperation() {
      if (this.standaloneBoolean) {
         this.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent evt) {
               Window[] win = UpdateManagerUI.this.getOwnedWindows();

               for (Window window : win) {
                  if (window.isShowing()) {
                     UpdateManagerUI.this.setDefaultCloseOperation(0);
                     return;
                  }
               }

               System.exit(0);
            }
         });
      }
   }

   @Override
   public void hyperlinkUpdate(HyperlinkEvent e) {
      if (e.getEventType() == EventType.ENTERED) {
         this.readUI.editor.setCursor(Cursor.getPredefinedCursor(12));
      } else if (e.getEventType() == EventType.EXITED) {
         this.readUI.editor.setCursor(Cursor.getPredefinedCursor(0));
      } else if (e.getEventType() == EventType.ACTIVATED) {
         CommonUtil.displayURL(e.getURL().toExternalForm());
      }
   }

   public boolean validateTheFile(String patchFile, boolean performPreValidation) {
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      JFrame frame = this.getFrame();
      boolean returnValue = true;
      this.common = new Common(dirToUnzip, patchFile, true, this.confProductName, performPreValidation);
      if (this.common.install(frame)) {
         this.patchPath.setText(patchFile);
         HashMap hashList = this.common.getTheCompatibleContext(this.confSubProductName);
         Vector conv = this.common.getTheContext();
         if ((conv.contains(this.confSubProductName) || conv.contains("NoContext")) && hashList.isEmpty()) {
         }

         this.readmeButton.setEnabled(true);
         this.previewButton.setEnabled(true);
         this.installButton.setEnabled(true);
      } else {
         this.readmeButton.setEnabled(false);
         this.previewButton.setEnabled(false);
         this.installButton.setEnabled(false);
         if (this.patchPath != null && this.patchPath.getText() != null && !this.patchPath.getText().trim().isEmpty()) {
            this.patchPath.setText("");
         }

         returnValue = false;
      }

      this.setCursor(new Cursor(0));
      return returnValue;
   }

   public void readmeActionPerformed() {
      this.readmeButton.setEnabled(false);
      this.setCursor(new Cursor(3));
      XmlData infXmlData = UpdateManagerUtil.getXmlData();
      String location = infXmlData.getReadMe(
         UpdateManager.getReadmeVersion(),
         Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", infXmlData.getPatchVersion()),
         "language:" + (UpdateManager.getReadmeLanguage() != null ? UpdateManager.getLanguage() : ""),
         "edition:" + (UpdateManager.getReadmeEdition() != null ? UpdateManager.getReadmeEdition() : "")
      );
      boolean createReadMeProps = true;

      try {
         this.writeReadMe(location);
      } catch (NullPointerException var5) {
         location = "";
         createReadMeProps = false;
      }

      if (createReadMeProps) {
         Backup.createReadMeProps(UpdateManager.getReadmeVersion(), UpdateManager.getReadmeLanguage(), UpdateManager.getReadmeEdition());
      }

      if (!location.startsWith("http://") && !location.startsWith("https://") && !location.startsWith("file://")) {
         this.displayReadme(location);
      } else {
         CommonUtil.displayURL(location);
      }

      this.setCursor(new Cursor(0));
      this.readmeButton.setEnabled(true);
   }

   private void writeReadMe(String location) {
      try {
         String newLocation = location;
         if (location.startsWith("file://")) {
            String file = "file://";
            newLocation = location.substring(location.indexOf("file://") + file.length()).trim();
         }

         if (!newLocation.startsWith("http://") && !newLocation.startsWith("https://") && !Files.exists(Paths.get(newLocation))) {
            try (ZipFile zipFile = new ZipFile(Paths.get(this.patchPath.getText()).toFile())) {
               ZipEntry zipFileEntry = zipFile.getEntry(Paths.get(newLocation).getFileName().toString());
               Unzipper.extractPatches(zipFile.getInputStream(zipFileEntry), newLocation);
            }
         }
      } catch (NullPointerException var17) {
         out.warning(var17.getMessage());
         throw var17;
      } catch (IOException var18) {
         out.log(Level.WARNING, "Some exception occurred while writing readme file :", (Throwable)var18);
      }
   }

   private void displayReadme(String location) {
      String title = this.common.getPatchVersion() + " version";
      ReadmeUI readme = new ReadmeUI();
      ReadMeWrapper reme = new ReadMeWrapper(this.getFrame());
      reme.setModal(true);
      readme.setReadmeTitle(CommonUtil.getString("The Readme for") + " " + title + " " + CommonUtil.getString("is shown below"));
      reme.setDialogTitle(title + " " + CommonUtil.getString("Readme") + " ");
      reme.init();
      reme.addReadMePanel(readme);
      reme.setPage(location);
      reme.showCornered();
   }

   public void diffViewerActionPerformed() {
      this.previewButton.setEnabled(false);
      this.setCursor(new Cursor(3));
      String patchFile = this.patchPath.getText();
      new DiffUtility(
         this.getFrame(), this.confProductName, UpdateManager.getProductVersion(UpdateManager.getUpdateConfPath()), this.confSubProductName, patchFile
      );
      this.setCursor(new Cursor(0));
      this.previewButton.setEnabled(true);
   }

   private void installActionPerformed(String patchFilePath) {
      this.installButton.setEnabled(false);

      try {
         if (UpdateManagerUtil.isContainerOfPatches(patchFilePath)) {
            if (UpdateManager.getAlreadyAppliedPatchesCount() == 0) {
               Unzipper.extractPatchesFromPatch(patchFilePath, UpdateManagerUtil.getHomeDirectory());
            }

            new Thread(new Runnable() {
               @Override
               public void run() {
                  new AutoApplyPatches().applyPatches(null);
               }
            }).start();
            return;
         }
      } catch (Throwable var15) {
         Logger.getLogger(UpdateManagerUI.class.getName()).log(Level.SEVERE, var15.getMessage(), var15);
         return;
      }

      InstallUI install = new InstallUI(
         this.getFrame(), this.confProductName, UpdateManager.getProductVersion(UpdateManager.getUpdateConfPath()), this.confSubProductName
      );
      install.init();
      install.setWaitCursor(true);
      install.setModal(true);
      this.cardPanel = install.getCardPanel();
      UpdateManagerUtil.setParent(install);
      String CardName = this.cardPanel.getSelectedCardName();
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      List<String> alist = null;
      ArrayList logsList = null;
      install.setCommonObject(this.common);
      String patchVersion = this.common.getPatchVersion();
      HashMap hashList = this.common.getTheCompatibleContext(this.confSubProductName);
      Vector conv = this.common.getTheContext();
      if (!conv.contains(this.confSubProductName) && !conv.contains("NoContext")) {
         JOptionPane.showMessageDialog(
            this.getFrame(),
            resourceBundle.getString("The selected Service Pack does not contains Mandatory upgrade "),
            resourceBundle.getString("Information"),
            1
         );
      } else {
         if (hashList.isEmpty()) {
            List<String> var16 = new ArrayList();
            if (conv.contains("NoContext")) {
               var16.add("NoContext");
            } else {
               var16.add(this.confSubProductName);
            }

            String homeDirectory = UpdateManagerUtil.getHomeDirectory();
            String confPath = Paths.get(homeDirectory, "conf").toString();
            if (!CertificateUtil.isKeyStoreExists(confPath)
               || PatchIntegrityVerifier.verifyPatch(patchFilePath, confPath, UpdateManager.getInstanceConfig().getKeyStorePassword())
                  == PatchIntegrityState.SIGNATURE_DOES_NOT_MATCH) {
               this.importCertificateActionPerformed();
            }

            ApplyPatch apply = new ApplyPatch(new ArrayList(var16), dirToUnzip, patchVersion, this.common, true, this.getFrame());
            if (apply.isPatchAlreadyInstalled()) {
               JOptionPane.showMessageDialog(
                  this.getFrame(), resourceBundle.getString("The selected Service Pack is already installed"), resourceBundle.getString("Information"), 1
               );
               return;
            }

            logsList = apply.getSelectedContext();
            InstallProgress inProgress = (InstallProgress)this.cardPanel.getCard("third");
            inProgress.setInstallDirectory(dirToUnzip);
            inProgress.setPPMSize("0 ");
            install.setNextButtonText(resourceBundle.getString("Finish"));
            install.setCancelButtonText(resourceBundle.getString("Close"));
            install.disableButtons(false);
            this.cardPanel.showCard("third");
            Thread installThread = new Thread(apply);
            installThread.start();
            install.showDialog(true);
         } else {
            boolean isContextInstalled = this.contextInPatch(hashList, this.common.getContextTable(), patchFilePath, patchVersion, this.cardPanel);
            if (!isContextInstalled) {
               JOptionPane.showMessageDialog(
                  this.getFrame(), resourceBundle.getString("The selected Service Pack is already installed"), resourceBundle.getString("Information"), 1
               );
               return;
            }

            install.setWaitCursor(false);
            install.setCancelButtonText(resourceBundle.getString("Cancel"));
            install.setNextButtonText(resourceBundle.getString("Finish"));
            install.setNextButtonEnabled(true);
            this.cardPanel.showCard("second");
            install.showDialog(true);
         }

         this.installButton.setEnabled(!UpdateManager.isPatchAppliedSuccessfully(Paths.get(patchFilePath)));
      }
   }

   private boolean contextInPatch(HashMap hash, Hashtable table, String patchPath, String versionDir, CardPanel cardPanel) {
      Object[] hashContext = hash.keySet().toArray();
      int size = hashContext.length;
      NonEditableTableModel dm = new NonEditableTableModel(0, 2);
      ContextScreen contextScreen = (ContextScreen)cardPanel.getCard("second");
      contextScreen.JTable1.setModel(dm);
      contextScreen.setOptionalContext(hash);
      contextScreen.setContextTable(table);
      contextScreen.setPatchFilePath(patchPath);
      contextScreen.JTable1.setShowGrid(false);
      contextScreen.JTable1.setTableHeader(null);
      TableColumn firstColumn = contextScreen.JTable1.getColumnModel().getColumn(0);
      firstColumn.setMaxWidth(25);
      firstColumn.setMinWidth(25);
      firstColumn.setCellRenderer(new UpdateManagerUI.CheckBoxRenderer());
      firstColumn.setCellEditor(new UpdateManagerUI.CheckBoxEditor(new JCheckBox()));
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile verProfile = null;
      boolean filePresent = false;
      if (new File(specsFile).exists()) {
         verProfile = VersionProfile.getInstance();
         filePresent = true;
         verProfile.readDocument(specsFile, false, false);
         if (verProfile.getRootElement() == null) {
            throw new RuntimeException("\"" + specsFile + "\" which holds already applied patch details is Empty.");
         }
      }

      Object[] val = new Object[2];

      for (int i = size; i > 0; i--) {
         String select = (String)hashContext[i - 1];
         if (filePresent) {
            int contextInt = verProfile.isContextPresent(versionDir, select, specsFile);
            if (contextInt == 6 || contextInt == 0) {
               val[0] = new JCheckBox();
               val[1] = select;
               dm.addRow(val);
            }
         } else {
            val[0] = new JCheckBox();
            val[1] = select;
            dm.addRow(val);
         }
      }

      int rowCount = contextScreen.JTable1.getRowCount();
      if (rowCount == 0) {
         return false;
      } else {
         contextScreen.JTable1.setRowSelectionInterval(0, 0);
         return true;
      }
   }

   public boolean getInnerCheckBoxState() {
      return this.innerCheckBoxEnabled;
   }

   public void setInnerCheckBoxState(boolean bool) {
      this.innerCheckBoxEnabled = bool;
   }

   public void setCheckBoxCount(int count) {
      this.checkBoxCount = count;
   }

   public void showUI(boolean bl) {
      super.setVisible(bl);
   }

   public void callActionPerformed(String patchPath) {
      this.setCursor(new Cursor(3));
      this.installActionPerformed(patchPath);
      this.setCursor(new Cursor(0));
   }

   public void setPPMPath(String path) {
      this.patchPath.setText(path.trim());
   }

   public String getPPMPath() {
      return this.patchPath.getText().trim();
   }

   public String getReadMeUrlToDisplay(String url, int readMeType, String patchToAppend) {
      if (readMeType == 2) {
         url = UpdateManagerUtil.getHomeDirectory() + File.separator + patchToAppend + File.separator + url;
      }

      return url;
   }

   public void readMeMouseCLick(JLabel readMeLabel, final String readUrl, int readMe, String appendUrl) {
      final int rmurlType = readMe;
      final String pathToAppend = appendUrl;
      readMeLabel.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent e) {
            UpdateManagerUtil.displayReadMe(readUrl, rmurlType, pathToAppend);
         }
      });
   }

   private String breakReadMeUrl(String readmeURL) {
      try {
         if (readmeURL != null && readmeURL.length() > 38) {
            readmeURL = readmeURL.substring(0, 38) + "<br>" + readmeURL.substring(38);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return readmeURL;
   }

   void importCertificateActionPerformed() {
      ImportCertificateDialog importCertificateDialog = new ImportCertificateDialog();
      importCertificateDialog.pack();
      importCertificateDialog.setModal(true);
      importCertificateDialog.setVisible(true);
   }

   class BrowsePatchButtonAction implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         UpdateManagerUI.this.browsePatchButton.setEnabled(false);
         UpdateManagerUI.this.setCursor(new Cursor(3));
         JFileChooser fileChooser = new JFileChooser();
         fileChooser.setCurrentDirectory(new File(System.getProperty("user.dir")));
         fileChooser.setFileSelectionMode(0);
         fileChooser.setDialogTitle(CommonUtil.getString(MessageConstants.SELECT_FILE));
         fileChooser.removeChoosableFileFilter(fileChooser.getFileFilter());
         fileChooser.addChoosableFileFilter(new PatchFilter("ppm"));
         int fileChosen = fileChooser.showOpenDialog(UpdateManagerUI.this.getFrame());
         UpdateManagerUI.this.browsePatchButton.setEnabled(true);
         if (fileChosen != 0) {
            UpdateManagerUI.this.setCursor(new Cursor(0));
         } else {
            File selFile = fileChooser.getSelectedFile();
            if (!selFile.exists()) {
               JOptionPane.showMessageDialog(
                  UpdateManagerUI.this.getFrame(),
                  UpdateManagerUI.resourceBundle.getString("The file that you have specified does not exist."),
                  UpdateManagerUI.resourceBundle.getString("Error"),
                  2
               );
               UpdateManagerUI.this.setCursor(new Cursor(0));
            } else {
               final String patchFile = selFile.getAbsolutePath().trim();
               UpdateManager.setPatchPath(patchFile);
               new Thread(new Runnable() {
                  @Override
                  public void run() {
                     UpdateManagerUI.this.validateTheFile(patchFile, true);
                  }
               }, "BrowseThread").start();
            }
         }
      }
   }

   class CheckBoxEditor extends DefaultCellEditor implements ItemListener {
      private JCheckBox comp;
      private JTable table;

      public CheckBoxEditor(JCheckBox checkBox) {
         super(checkBox);
      }

      @Override
      public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
         this.table = table;
         if (value == null) {
            return null;
         } else {
            this.comp = (JCheckBox)value;
            if (isSelected) {
               this.comp.setBackground(Color.white);
               this.comp.setForeground(Color.white);
            } else {
               Color bg = table.getSelectionBackground();
               this.comp.setBackground(bg);
               Color fg = table.getSelectionForeground();
               this.comp.setForeground(fg);
            }

            this.comp.addItemListener(this);
            return this.comp;
         }
      }

      @Override
      public Object getCellEditorValue() {
         this.comp.removeItemListener(this);
         return this.comp;
      }

      @Override
      public void itemStateChanged(ItemEvent e) {
         super.fireEditingStopped();
         NonEditableTableModel dtm = (NonEditableTableModel)this.table.getModel();
         int count = dtm.getRowCount();
         UpdateManagerUI.this.innerCheckBoxEnabled = true;
         if (this.comp.isSelected()) {
            UpdateManagerUI.this.checkBoxCount++;
         } else if (UpdateManagerUI.this.checkBoxCount > 0) {
            UpdateManagerUI.this.checkBoxCount--;
         }

         ContextScreen conScreen = (ContextScreen)UpdateManagerUI.this.cardPanel.getCard("second");
         if (count == UpdateManagerUI.this.checkBoxCount) {
            conScreen.JCheckBox1.setSelected(true);
         } else if (UpdateManagerUI.this.checkBoxCount == 0) {
            conScreen.JCheckBox1.setSelected(false);
         } else if (conScreen.JCheckBox1.isSelected()) {
            conScreen.JCheckBox1.setSelected(false);
         }

         conScreen.JCheckBox1.repaint();
      }
   }

   class CheckBoxRenderer implements TableCellRenderer {
      @Override
      public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
         if (value == null) {
            return null;
         } else {
            Component comp = (Component)value;
            if (isSelected) {
               Color bg = table.getSelectionBackground();
               comp.setBackground(bg);
               Color fg = table.getSelectionForeground();
               comp.setForeground(fg);
            } else {
               comp.setBackground(Color.white);
               comp.setForeground(Color.white);
            }

            return comp;
         }
      }
   }

   class DetailsButtonAction implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         new Thread(new Runnable() {
            @Override
            public void run() {
               UpdateManagerUI.this.detailsActionPerformed();
            }
         }, "DetailsThread").start();
      }
   }

   class ExitButtonAction implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         if (UpdateManagerUI.this.standaloneBoolean) {
            System.exit(0);
         } else {
            UpdateManagerUI.this.setVisible(false);
         }
      }
   }

   class ImportCertificateButtonAction implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         UpdateManagerUI.this.importCertificateActionPerformed();
      }
   }

   class InstallButtonAction implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         UpdateManagerUI.this.setCursor(new Cursor(3));
         UpdateManagerUI.this.installActionPerformed(UpdateManagerUI.this.patchPath.getText().trim());
         UpdateManagerUI.this.setCursor(new Cursor(0));
      }
   }

   class InstalledServicePackListAction implements ListSelectionListener, Serializable {
      @Override
      public void valueChanged(ListSelectionEvent arg0) {
         String selected = UpdateManagerUI.this.installedServicePackList.getSelectedValue();
         int selectedIndex = UpdateManagerUI.this.installedServicePackList.getSelectedIndex();
         if (selected != null && selectedIndex != -1) {
            UpdateManagerUI.this.uninstallButton.setEnabled(UpdateManagerUtil.getAllowUninstalltion());
            UpdateManagerUI.this.detailsButton.setEnabled(true);
         } else {
            UpdateManagerUI.this.uninstallButton.setEnabled(false);
            UpdateManagerUI.this.detailsButton.setEnabled(false);
         }
      }
   }

   class InstalledServicePackMouseAction extends MouseAdapter implements Serializable {
      @Override
      public void mouseClicked(MouseEvent mouseEvent) {
         if (mouseEvent.getClickCount() == 2) {
            new Thread(new Runnable() {
               @Override
               public void run() {
                  UpdateManagerUI.this.detailsActionPerformed();
               }
            }, "DoubleClickDetailsThread").start();
         }
      }
   }

   static class MainHelpButtonAction implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         CommonUtil.displayURL(UpdateManagerUtil.getHelpHtmlFilePath());
      }
   }

   class MyCellRenderer extends JLabel implements ListCellRenderer {
      @Override
      public Component getListCellRendererComponent(JList list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
         String s = value.toString();
         this.setText(s);
         this.setOpaque(true);
         if (isSelected) {
            this.setBackground(new Color(204, 204, 255));
            this.setForeground(Color.black);
            this.setFPColor(s);
         } else {
            this.setBackground(list.getBackground());
            this.setForeground(list.getForeground());
            this.setFPColor(s);
         }

         this.setEnabled(list.isEnabled());
         this.setFont(list.getFont());
         return this;
      }

      private void setFPColor(String s) {
         if (UpdateManagerUI.this.fpackList.contains(s)) {
            this.setForeground(Color.blue);
         }
      }
   }

   class PatchPathAction extends KeyAdapter implements Serializable {
      @Override
      public void keyReleased(KeyEvent keyEvent) {
         final String patchFile = UpdateManagerUI.this.patchPath.getText().trim();
         if (patchFile.equals("")) {
            UpdateManagerUI.this.readmeButton.setEnabled(false);
            UpdateManagerUI.this.previewButton.setEnabled(false);
            UpdateManagerUI.this.installButton.setEnabled(false);
         } else if (keyEvent.getKeyCode() == 10) {
            new Thread(new Runnable() {
               @Override
               public void run() {
                  UpdateManagerUI.this.validateTheFile(patchFile, true);
               }
            }, "EnterBrowseThread").start();
         } else if (keyEvent.getKeyCode() == 9) {
            new Thread(new Runnable() {
               @Override
               public void run() {
                  UpdateManagerUI.this.validateTheFile(patchFile, true);
               }
            }, "TabBrowseThread").start();
         } else {
            UpdateManagerUI.this.readmeButton.setEnabled(false);
            UpdateManagerUI.this.previewButton.setEnabled(false);
            UpdateManagerUI.this.installButton.setEnabled(false);
         }
      }
   }

   class ReadMeButtonAction implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         new Thread(new Runnable() {
            @Override
            public void run() {
               UpdateManagerUI.this.readmeActionPerformed();
            }
         }, "MainReadmeThread").start();
      }
   }

   class UninstallButtonAction implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         UpdateManagerUI.this.uninstallActionPerformed();
      }
   }

   class UpdateManagerUIWindowAdapter extends WindowAdapter {
      @Override
      public void windowOpened(WindowEvent e) {
         UpdateManagerUI.this.patchPath.requestFocus();
      }

      @Override
      public void windowClosing(WindowEvent evt) {
         System.exit(0);
      }
   }

   class diffButton_diffButton_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         new Thread(new Runnable() {
            @Override
            public void run() {
               UpdateManagerUI.this.diffViewerActionPerformed();
            }
         }, "DiffViewerThread").start();
      }
   }
}
