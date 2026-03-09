package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.Serializable;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultFocusManager;
import javax.swing.FocusManager;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

public class InstallUI extends JDialog implements WindowListener, ParameterChangeListener {
   private static Logger out = Logger.getLogger(InstallUI.class.getName());
   private boolean initialized = false;
   private Applet applet = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   static BuilderResourceBundle resourceBundle = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel mainPanel = null;
   JButton backButton = null;
   JButton nextButton = null;
   JButton logButton = null;
   JButton cancelButton = null;
   CardPanel cardPanel = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   private String confProductName = null;
   private String confProductVersion = null;
   private String confSubProductName = null;
   private JFrame frame = null;
   public ArrayList alist = null;
   private Common common = null;
   private int checkBoxCount = 0;
   private boolean innerCheckBoxEnabled = false;
   private boolean readmeInFailure = false;
   private ArrayList logsList = null;
   private LoggingUtil logg = null;

   @Override
   public void setVisible(boolean bl) {
      if (bl) {
         this.init();
         this.start();
      } else {
         int state = UpdateManagerUtil.getInstallState();
         if (state == UpdateManagerUtil.INSTALL_IN_PROGRESS) {
            return;
         }
      }

      UpdateManagerUtil.setParent(null);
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

      resourceBundle = Utility.getBundle(this.localePropertiesFileName, this.getParameter("RESOURCE_LOCALE"), this.applet);
      if (!this.initialized) {
         this.setSize(this.getPreferredSize().width + 506, this.getPreferredSize().height + 411);
         this.setTitle(resourceBundle.getString("Installation Wizard "));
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

   public void setUpProperties() {
      this.setSize(new Dimension(425, 425));
      this.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent evt) {
            InstallUI.this.closingOperation();
         }
      });
      this.setLocationRelativeTo(this.frame);

      try {
         this.backButton.setHorizontalTextPosition(4);
         this.backButton.setText(resourceBundle.getString("Back"));
         this.backButton.setMnemonic(66);
      } catch (Exception var6) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.backButton, var6);
      }

      this.backButton.setFont(UpdateManagerUtil.getFont());

      try {
         this.logButton.setHorizontalTextPosition(4);
         this.logButton.setText(resourceBundle.getString("log"));
         this.logButton.setMnemonic('L');
         this.logButton.setEnabled(false);
      } catch (Exception var5) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.logButton, var5);
      }

      try {
         this.nextButton.setHorizontalTextPosition(4);
         this.nextButton.setText(resourceBundle.getString("Install..."));
         this.nextButton.setMnemonic('I');
         this.nextButton.setEnabled(false);
      } catch (Exception var4) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.nextButton, var4);
      }

      this.nextButton.setFont(UpdateManagerUtil.getFont());
      this.logButton.setFont(UpdateManagerUtil.getFont());

      try {
         this.cancelButton.setHorizontalTextPosition(4);
         this.cancelButton.setText(resourceBundle.getString("Cancel"));
      } catch (Exception var3) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.cancelButton, var3);
      }

      this.cancelButton.setFont(UpdateManagerUtil.getFont());

      try {
         String[] cardPanelcardAndClassNames_array = new String[]{
            resourceBundle.getString("first=com.adventnet.tools.update.installer.PatchScreen"),
            resourceBundle.getString("second=com.adventnet.tools.update.installer.ContextScreen"),
            resourceBundle.getString("third=com.adventnet.tools.update.installer.InstallProgress")
         };
         this.cardPanel.setCardAndClassNames(cardPanelcardAndClassNames_array);
      } catch (Exception var2) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.cardPanel, var2);
      }

      this.backButton.setPreferredSize(new Dimension(this.backButton.getPreferredSize().width + 11, this.backButton.getPreferredSize().height + 0));
      this.nextButton.setText("Next");
      this.nextButton.setMnemonic('N');
      this.logButton.setText("View Log >>");
      this.logButton.setMnemonic('L');
      this.logButton.setEnabled(false);
      this.backButton.setEnabled(false);
      this.cardPanel.showCard("first");
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.mainPanel = new JPanel();
      this.backButton = new JButton();
      this.nextButton = new JButton();
      this.logButton = new JButton();
      this.cancelButton = new JButton();
      this.cardPanel = new CardPanel(this.applet);
      this.initializeParameters();
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(0, 1, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.Top.add(this.mainPanel, this.cons);
      this.mainPanel.setLayout(new FlowLayout(3, 5, 5));
      this.mainPanel.add(this.nextButton);
      this.mainPanel.add(this.logButton);
      this.mainPanel.add(this.cancelButton);
      this.inset = new Insets(0, 0, 0, 0);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.cardPanel, this.cons);
   }

   public void setUpConnections() {
      InstallUI.nextButton_cardPanel_conn nextButton_cardPanel_conn1 = new InstallUI.nextButton_cardPanel_conn();
      this.nextButton.addActionListener(nextButton_cardPanel_conn1);
      InstallUI.logButton_cardPanel_conn logButton_cardPanel_conn1 = new InstallUI.logButton_cardPanel_conn();
      this.logButton.addActionListener(logButton_cardPanel_conn1);
      InstallUI.cancelButton_cardPanel_conn cancelButton_cardPanel_conn1 = new InstallUI.cancelButton_cardPanel_conn();
      this.cancelButton.addActionListener(cancelButton_cardPanel_conn1);
      InstallUI.backButton_cardPanel_conn backButton_cardPanel_conn1 = new InstallUI.backButton_cardPanel_conn();
      this.backButton.addActionListener(backButton_cardPanel_conn1);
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

   public InstallUI() {
      this.pack();
      this.addWinListenerWithEscSupport();
   }

   public InstallUI(Applet applet) {
      this.applet = applet;
      this.pack();
      this.setDefaultCloseOperation(2);
      this.addWinListenerWithEscSupport();
   }

   public InstallUI(JFrame owner, String confProductName, String confProductVersion, String confSubProductName) {
      super((Frame)owner);
      this.frame = owner;
      this.confProductName = confProductName;
      this.confProductVersion = confProductVersion;
      this.confSubProductName = confSubProductName;
      this.pack();
      this.addWinListenerWithEscSupport();
   }

   private boolean contextInPatch(HashMap hash, Hashtable table, String patchPath, String versionDir) {
      Object[] hashContext = hash.keySet().toArray();
      int size = hashContext.length;
      NonEditableTableModel dm = new NonEditableTableModel(0, 2);
      ContextScreen contextScreen = (ContextScreen)this.cardPanel.getCard("second");
      contextScreen.JTable1.setModel(dm);
      contextScreen.setOptionalContext(hash);
      contextScreen.setContextTable(table);
      contextScreen.setPatchFilePath(patchPath);
      contextScreen.JTable1.setShowGrid(false);
      contextScreen.JTable1.setTableHeader(null);
      TableColumn firstColumn = contextScreen.JTable1.getColumnModel().getColumn(0);
      firstColumn.setMaxWidth(25);
      firstColumn.setMinWidth(25);
      firstColumn.setCellRenderer(new InstallUI.CheckBoxRenderer());
      firstColumn.setCellEditor(new InstallUI.CheckBoxEditor(new JCheckBox()));
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile verProfile = null;
      boolean filePresent = false;
      if (new File(specsFile).exists()) {
         verProfile = VersionProfile.getInstance();
         filePresent = true;
         verProfile.readDocument(specsFile, false, false);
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

   private String[] getTableHeader(String title, String option) {
      return new String[]{title, option};
   }

   public void installActionPerformed() {
      UpdateManagerUtil.setParent(this.getDialog());
      String CardName = this.cardPanel.getSelectedCardName();
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      this.nextButton.setCursor(new Cursor(3));
      if (CardName.equals("first")) {
         PatchScreen pScreen = (PatchScreen)this.cardPanel.getSelectedCard();
         String patchPath = pScreen.patchPath.getText();
         File testFileName = new File(patchPath);
         if (!testFileName.exists()) {
            JOptionPane.showMessageDialog(
               this.getDialog(), resourceBundle.getString("The file that you have specified doesnot exist."), resourceBundle.getString("Error"), 2
            );
            return;
         }

         if (!patchPath.endsWith(".ppm")) {
            JOptionPane.showMessageDialog(
               this.getDialog(),
               resourceBundle.getString("The format of the file that you have specified is not compatible."),
               resourceBundle.getString("Error"),
               2
            );
            return;
         }

         this.common = pScreen.getCommon();
         if (this.common != null && !patchPath.equals("")) {
            HashMap hashList = this.common.getTheCompatibleContext(this.confSubProductName);
            Vector conv = this.common.getTheContext();
            String patchVersion = this.common.getPatchVersion();
            if (!conv.contains(this.confSubProductName) && !conv.contains("NoContext")) {
               JOptionPane.showMessageDialog(
                  this.getDialog(),
                  resourceBundle.getString("The selected Service Pack does not contains Mandatory upgrade "),
                  resourceBundle.getString("Information"),
                  1
               );
               return;
            }

            if (hashList.isEmpty()) {
               this.alist = new ArrayList();
               if (conv.contains("NoContext")) {
                  this.alist.add("NoContext");
               } else {
                  this.alist.add(this.confSubProductName);
               }

               ApplyPatch apply = new ApplyPatch(this.alist, dirToUnzip, patchVersion, this.common, true, this.frame);
               if (apply.isPatchAlreadyInstalled()) {
                  JOptionPane.showMessageDialog(
                     this.getDialog(), resourceBundle.getString("The selected Service Pack is already installed"), resourceBundle.getString("Information"), 1
                  );
                  return;
               }

               this.logsList = apply.getSelectedContext();
               InstallProgress inprogress = (InstallProgress)this.cardPanel.getCard("third");
               inprogress.setInstallDirectory(dirToUnzip);
               inprogress.setPPMSize("0 ");
               this.cancelButton.setText(resourceBundle.getString("Close"));
               this.cancelButton.setMnemonic('C');
               this.disableButtons(false);
               this.setCursor(new Cursor(3));
               this.cardPanel.showCard("third");
               Thread installThread = new Thread(apply);
               installThread.start();
            } else {
               boolean isContextInstalled = this.contextInPatch(hashList, this.common.getContextTable(), patchPath, patchVersion);
               if (!isContextInstalled) {
                  JOptionPane.showMessageDialog(
                     this.getDialog(), resourceBundle.getString("The selected Service Pack is already installed"), resourceBundle.getString("Information"), 1
                  );
                  return;
               }

               this.backButton.setEnabled(true);
               this.cancelButton.setText(resourceBundle.getString("Cancel"));
               this.nextButton.setText(resourceBundle.getString("Finish"));
               this.logButton.setText(resourceBundle.getString("View Log >>"));
               this.cardPanel.showCard("second");
            }
         }
      } else if (CardName.equals("second")) {
         ContextScreen conScreen = (ContextScreen)this.cardPanel.getSelectedCard();
         NonEditableTableModel dtm = (NonEditableTableModel)conScreen.JTable1.getModel();
         int count = dtm.getRowCount();
         this.alist = new ArrayList();
         this.alist.add(this.confSubProductName);

         for (int i = 0; i < count; i++) {
            JCheckBox jcb = (JCheckBox)dtm.getValueAt(i, 0);
            if (jcb.isSelected()) {
               this.alist.add(dtm.getValueAt(i, 1));
            }
         }

         String patchVersionx = this.common.getPatchVersion();
         ApplyPatch apply = new ApplyPatch(this.alist, dirToUnzip, patchVersionx, this.common, true, this.frame);
         if (apply.isPatchAlreadyInstalled()) {
            JOptionPane.showMessageDialog(
               this.getDialog(), resourceBundle.getString("Select an optional upgrade to install"), resourceBundle.getString("Information"), 1
            );
            return;
         }

         this.logsList = apply.getSelectedContext();
         InstallProgress inprogress = (InstallProgress)this.cardPanel.getCard("third");
         inprogress.setInstallDirectory(dirToUnzip);
         inprogress.setPPMSize("0 ");
         this.disableButtons(false);
         this.setCursor(new Cursor(3));
         this.cancelButton.setText(resourceBundle.getString("Close"));
         this.cancelButton.setMnemonic('C');
         this.cardPanel.showCard("third");
         Thread installThread = new Thread(apply);
         installThread.start();
      }

      this.nextButton.setCursor(new Cursor(0));
   }

   public void disableButtons(boolean bool) {
      this.nextButton.setEnabled(false);
      this.backButton.setEnabled(false);
      this.cancelButton.setEnabled(bool);
   }

   public void setDefaultCursor() {
      this.readmeInFailure = true;
      this.setCursor(new Cursor(0));
      this.disableButtons(true);
   }

   public void setWaitCursor(boolean bool) {
      if (bool) {
         this.setCursor(new Cursor(3));
      } else {
         this.setCursor(new Cursor(0));
      }
   }

   public void updateTheVersion() {
      ((UpdateManagerUI)this.frame).getVersionInfo();
   }

   public void enableTheButton() {
      this.disableButtons(true);
      DefaultFocusManager fm = (DefaultFocusManager)FocusManager.getCurrentManager();
      fm.focusNextComponent(this.nextButton);
      this.setCursor(new Cursor(0));
   }

   public void failure() {
      this.disableButtons(false);
   }

   public String getConfProductName() {
      return this.confProductName;
   }

   public String getConfProductVersion() {
      return this.confProductVersion;
   }

   public String getConfSubProductVersion() {
      return this.confSubProductName;
   }

   public JFrame getTopFrame() {
      return this.frame;
   }

   public JDialog getDialog() {
      return this;
   }

   public void addWinListenerWithEscSupport() {
      this.setDefaultCloseOperation(0);
      this.addWindowListener(this);
      KeyStroke escStroke = KeyStroke.getKeyStroke(27, 0);
      this.getRootPane().registerKeyboardAction(new InstallUI.EscListenerClass(), " ", escStroke, 2);
   }

   private void closingOperation() {
      int state = UpdateManagerUtil.getInstallState();
      if (state != UpdateManagerUtil.INSTALL_IN_PROGRESS) {
         this.setVisible(false);
         this.dispose();
      }
   }

   @Override
   public void windowClosing(WindowEvent e) {
      this.closingOperation();
   }

   @Override
   public void windowOpened(WindowEvent e) {
   }

   @Override
   public void windowClosed(WindowEvent e) {
   }

   @Override
   public void windowIconified(WindowEvent e) {
   }

   @Override
   public void windowDeiconified(WindowEvent e) {
   }

   @Override
   public void windowActivated(WindowEvent e) {
   }

   @Override
   public void windowDeactivated(WindowEvent e) {
   }

   public void setNextButtonEnabled(boolean bool) {
      this.nextButton.setEnabled(bool);
   }

   public void setCheckBoxCount(int count) {
      this.checkBoxCount = count;
   }

   public boolean getInnerCheckBoxState() {
      return this.innerCheckBoxEnabled;
   }

   public void setInnerCheckBoxState(boolean bool) {
      this.innerCheckBoxEnabled = bool;
   }

   private void showLogsDialog() {
      new Thread(new Runnable() {
         @Override
         public void run() {
            ContextReadme read = new ContextReadme();
            String pVersion = InstallUI.this.common.getPatchVersion();
            if (InstallUI.this.logsList != null) {
               read.displayLogsDialog(InstallUI.this.logsList, InstallUI.this.getDialog(), pVersion);
            }
         }
      }, "InstallLogsThread").start();
   }

   public CardPanel getCardPanel() {
      return this.cardPanel;
   }

   public void showDialog(boolean bool) {
      super.setVisible(bool);
   }

   public void setCancelButtonText(String text) {
      this.cancelButton.setText(text);
      this.cancelButton.setMnemonic('C');
   }

   public void setNextButtonText(String text) {
      this.nextButton.setText(text);
   }

   public void setCommonObject(Common com) {
      this.common = com;
   }

   public void enableLogButton() {
      this.logButton.setEnabled(true);
   }

   public void disableLogButton() {
      this.logButton.setEnabled(false);
   }

   private void displayTabbedReadMe(String path) {
      String patchVersion = this.common.getPatchVersion();
      ReadmeUI readme = new ReadmeUI();
      ReadMeWrapper reme = new ReadMeWrapper(this.getDialog());
      reme.setModal(true);
      readme.setReadmeTitle(CommonUtil.getString("The Readme for ") + patchVersion + CommonUtil.getString(" is shown below"));
      reme.setDialogTitle(patchVersion + CommonUtil.getString(" Readme "));
      reme.init();
      JTabbedPane tabbedPane = new JTabbedPane();
      String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
      String specsFile = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
      VersionProfile verProfile = VersionProfile.getInstance();
      verProfile.readDocument(specsFile, false, false);
      String[] contextArray = verProfile.getTheContext(patchVersion);
      int arrayLength = contextArray.length;
      StringBuffer appendLogs = new StringBuffer();
      appendLogs.append(patchVersion + " \n\n");

      for (int k = 0; k < arrayLength; k++) {
         String con = contextArray[k];
         String logName = null;
         if (con.equals("NoContext")) {
            logName = patchVersion + "log.txt";
            File noContextLogFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "logs" + File.separator + logName);
            StringBuffer append = getTheLogs(noContextLogFile);
            if (append != null) {
               appendLogs.append(append.toString());
            }
            break;
         }

         logName = patchVersion + con + "log.txt";
         File noContextLogFile = new File(dirToUnzip + File.separator + "Patch" + File.separator + "logs" + File.separator + logName);
         StringBuffer append = getTheLogs(noContextLogFile);
         if (append != null) {
            appendLogs.append(con + " context\n\n");
            appendLogs.append(append.toString());
            appendLogs.append("---------------------------------------------------------------------------------------------------\n\n");
         }
      }

      LogsUI logsUI = new LogsUI();
      logsUI.init();
      if (appendLogs != null) {
         logsUI.logsTextArea.append(appendLogs.toString());
      }

      tabbedPane.addTab(CommonUtil.getString("Readme"), readme);
      tabbedPane.addTab(CommonUtil.getString("Installed files"), logsUI);
      reme.addTabbedPane(tabbedPane);
      reme.setPage(path);
      reme.showCornered();
   }

   private static StringBuffer getTheLogs(File file) {
      if (!file.exists()) {
         return null;
      } else {
         StringBuffer strBuffer = new StringBuffer();

         try (BufferedReader is = new BufferedReader(new FileReader(file))) {
            String buffer = null;

            while (true) {
               buffer = is.readLine();
               if (buffer == null) {
                  break;
               }

               strBuffer.append(buffer + "\n");
            }
         } catch (Exception var15) {
            out.log(Level.WARNING, "Some exception occurred while reading the logs", (Throwable)var15);
         }

         return strBuffer;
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
         InstallUI.this.innerCheckBoxEnabled = true;
         if (this.comp.isSelected()) {
            InstallUI.this.checkBoxCount++;
         } else if (InstallUI.this.checkBoxCount > 0) {
            InstallUI.this.checkBoxCount--;
         }

         ContextScreen conScreen = (ContextScreen)InstallUI.this.cardPanel.getCard("second");
         if (count == InstallUI.this.checkBoxCount) {
            conScreen.JCheckBox1.setSelected(true);
         } else if (InstallUI.this.checkBoxCount == 0) {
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

   public class EscListenerClass implements ActionListener {
      @Override
      public void actionPerformed(ActionEvent aEvtArg) {
         InstallUI.this.closingOperation();
         InstallUI.this.windowClosing(new WindowEvent(InstallUI.this, 201));
      }
   }

   class backButton_cardPanel_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         String CardName = InstallUI.this.cardPanel.getSelectedCardName();
         if (CardName.equals("third")) {
            InstallUI.this.nextButton.setText(InstallUI.resourceBundle.getString("Next"));
            InstallUI.this.nextButton.setMnemonic('N');
            InstallUI.this.cancelButton.setText(InstallUI.resourceBundle.getString("Cancel"));
            InstallUI.this.cardPanel.showCard("second");
         } else if (CardName.equals("second")) {
            InstallUI.this.nextButton.setText(InstallUI.resourceBundle.getString("Next"));
            InstallUI.this.nextButton.setMnemonic('N');
            InstallUI.this.cancelButton.setText(InstallUI.resourceBundle.getString("Cancel"));
            InstallUI.this.backButton.setEnabled(false);
            InstallUI.this.cardPanel.showCard("first");
         }
      }
   }

   class cancelButton_cardPanel_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         String CardName = InstallUI.this.cardPanel.getSelectedCardName();
         if (CardName.equals("third")) {
            InstallProgress ipScreen = (InstallProgress)InstallUI.this.cardPanel.getSelectedCard();
            boolean bool = ipScreen.closeCheckBox.isSelected();
            if (bool) {
               InstallUI.this.setVisible(false);
               InstallUI.this.dispose();
               if (InstallUI.this.readmeInFailure) {
                  InstallUI.this.showLogsDialog();
               } else {
                  new Thread(
                        new Runnable() {
                           @Override
                           public void run() {
                              XmlData infXmlData = UpdateManagerUtil.getXmlData();
                              Properties props = UpdateManagerUtil.getReadmeProps(infXmlData);
                              String location = infXmlData.getReadMe(
                                 props.getProperty("productVersion"),
                                 Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", infXmlData.getPatchVersion()),
                                 "language:" + props.getProperty("language"),
                                 "edition:" + props.getProperty("edition")
                              );
                              if (!location.startsWith("http://") && !location.startsWith("https://") && !location.startsWith("file://")) {
                                 InstallUI.this.displayTabbedReadMe(location);
                              } else {
                                 CommonUtil.displayURL(location);
                              }
                           }
                        },
                        "InstallReadmeThread"
                     )
                     .start();
               }
            } else {
               InstallUI.this.setVisible(false);
               InstallUI.this.dispose();
            }
         } else {
            InstallUI.this.setVisible(false);
            InstallUI.this.dispose();
         }
      }
   }

   class logButton_cardPanel_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         LoggingUtil logg = new LoggingUtil();
         logg.showError(InstallUI.this.frame);
      }
   }

   class nextButton_cardPanel_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         InstallUI.this.installActionPerformed();
         InstallUI.this.nextButton.setCursor(new Cursor(0));
      }
   }
}
