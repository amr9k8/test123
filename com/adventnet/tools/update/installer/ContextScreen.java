package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateData;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.io.File;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.border.BevelBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

public class ContextScreen extends JPanel implements ListSelectionListener, ParameterChangeListener {
   private boolean initialized = false;
   private Applet applet = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   static BuilderResourceBundle resourceBundle = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel11 = null;
   JPanel JPanel31 = null;
   JLabel OptionalPatchImage = null;
   JTextArea JLabel21 = null;
   JLabel JLabel3 = null;
   ContextSensitiveHelpButton contextHelpButton = null;
   JPanel JPanel4 = null;
   JScrollPane scrollPane = null;
   JTable JTable1 = null;
   JCheckBox JCheckBox1 = null;
   JPanel JPanel1 = null;
   JTextArea descLabel = null;
   JButton JButton1 = null;
   JSeparator JSeparator11 = null;
   JLabel descTitleLabel = null;
   JLabel InstallImage1 = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   private HashMap optionalContext = null;
   private Hashtable contextTable = null;
   private String patchPath = null;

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
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 462, this.getPreferredSize().height + 452));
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
      try {
         this.JPanel11.setBorder(new BevelBorder(0));
      } catch (Exception var14) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JPanel11, var14);
      }

      try {
         this.OptionalPatchImage.setHorizontalAlignment(2);
         this.OptionalPatchImage.setForeground(new Color(-16777216));
         this.OptionalPatchImage.setHorizontalTextPosition(4);
         this.OptionalPatchImage.setVerticalTextPosition(1);
      } catch (Exception var13) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.OptionalPatchImage, var13);
      }

      this.OptionalPatchImage.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/context_install.png", this.applet, true));
      this.OptionalPatchImage.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel21.setForeground(new Color(-16777216));
         this.JLabel21.setBackground(new Color(-3355444));
         this.JLabel21.setLineWrap(true);
         this.JLabel21.setWrapStyleWord(true);
         this.JLabel21.setEditable(false);
         this.JLabel21
            .setText(
               resourceBundle.getString(
                  "Apart from the mandatory updates, this Service Pack also provides other optional upgrades. You can choose to install them if required. Select the required items listed below for installation."
               )
            );
      } catch (Exception var12) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel21, var12);
      }

      this.JLabel21.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel3.setHorizontalAlignment(2);
         this.JLabel3.setForeground(new Color(-16777216));
         this.JLabel3.setHorizontalTextPosition(4);
         this.JLabel3.setFont(UpdateManagerUtil.getBoldFont());
         this.JLabel3.setText(resourceBundle.getString("Optional Upgrades"));
      } catch (Exception var11) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel3, var11);
      }

      try {
         this.contextHelpButton.setHorizontalTextPosition(4);
         this.contextHelpButton.setText(resourceBundle.getString(""));
         this.contextHelpButton.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/context_help.png", this.applet, true));
         this.contextHelpButton.setPreferredSize(new Dimension(32, 27));
         this.contextHelpButton.setMaximumSize(new Dimension(32, 27));
         this.contextHelpButton.setMinimumSize(new Dimension(32, 27));
      } catch (Exception var10) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.contextHelpButton, var10);
      }

      this.contextHelpButton.setFont(UpdateManagerUtil.getFont());

      try {
         this.scrollPane.setForeground(new Color(-16777216));
         this.scrollPane.setAlignmentY(0.0F);
      } catch (Exception var9) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.scrollPane, var9);
      }

      this.scrollPane.setFont(UpdateManagerUtil.getFont());

      try {
         this.JTable1.setCellSelectionEnabled(false);
         this.JTable1.setRowSelectionAllowed(true);
      } catch (Exception var8) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JTable1, var8);
      }

      ListSelectionModel rowSM = this.JTable1.getSelectionModel();
      rowSM.setSelectionMode(0);
      rowSM.addListSelectionListener(this);

      try {
         this.JCheckBox1.setHorizontalTextPosition(4);
         this.JCheckBox1.setText(resourceBundle.getString("Select All"));
         this.JCheckBox1.setMnemonic('S');
      } catch (Exception var7) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JCheckBox1, var7);
      }

      this.JCheckBox1.setFont(UpdateManagerUtil.getFont());

      try {
         this.descLabel.setForeground(new Color(-16777216));
         this.descLabel.setLineWrap(true);
         this.descLabel.setWrapStyleWord(true);
         this.descLabel.setBackground(new Color(-3355444));
         this.descLabel.setEditable(false);
      } catch (Exception var6) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.descLabel, var6);
      }

      this.descLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JButton1.setHorizontalTextPosition(4);
         this.JButton1.setMnemonic('R');
         this.JButton1.setText(resourceBundle.getString("Show Readme"));
      } catch (Exception var5) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JButton1, var5);
      }

      this.JButton1.setFont(UpdateManagerUtil.getFont());

      try {
         this.descTitleLabel.setHorizontalAlignment(2);
         this.descTitleLabel.setForeground(new Color(-16777216));
         this.descTitleLabel.setHorizontalTextPosition(4);
         this.descTitleLabel.setText(resourceBundle.getString("Description"));
      } catch (Exception var4) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.descTitleLabel, var4);
      }

      this.descTitleLabel.setFont(UpdateManagerUtil.getBoldFont());

      try {
         this.InstallImage1.setHorizontalAlignment(2);
         this.InstallImage1.setForeground(new Color(-16777216));
         this.InstallImage1.setHorizontalTextPosition(4);
         this.InstallImage1.setVerticalAlignment(0);
         this.InstallImage1.setVerticalTextPosition(0);
      } catch (Exception var3) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.InstallImage1, var3);
      }

      this.InstallImage1.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/readme.png", this.applet, true));
      this.InstallImage1.setFont(UpdateManagerUtil.getFont());
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.JPanel11 = new JPanel();
      this.JPanel31 = new JPanel();
      this.OptionalPatchImage = new JLabel();
      this.JLabel21 = new JTextArea();
      this.JLabel3 = new JLabel();
      this.contextHelpButton = new ContextSensitiveHelpButton(
         "./com/adventnet/tools/update/installer/images/help_icon.png", "./com/adventnet/tools/update/installer/images/no_help_icon.png"
      );
      this.JPanel4 = new JPanel();
      this.scrollPane = new JScrollPane();
      this.JTable1 = new JTable();
      this.JCheckBox1 = new JCheckBox();
      this.JPanel1 = new JPanel();
      this.descLabel = new JTextArea();
      this.JButton1 = new JButton();
      this.JSeparator11 = new JSeparator();
      this.descTitleLabel = new JLabel();
      this.InstallImage1 = new JLabel();
      this.initializeParameters();
      this.contextHelpButton = ContextSensitiveHelpButton.getHelpButton(
         UpdateManagerUtil.getHelpXmlFilePath(),
         UpdateManagerUtil.getHelpHtmlFilePath(),
         "./com/adventnet/tools/update/installer/images/help_icon.png",
         "./com/adventnet/tools/update/installer/images/no_help_icon.png"
      );
      this.contextHelpButton.setHelpWindowSize(new Dimension(400, 75));
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(10, 10, 10, 10);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.JPanel11, this.cons);
      this.JPanel11.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 5, 0, 5);
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel11.add(this.JPanel31, this.cons);
      this.JPanel31.setLayout(new GridBagLayout());
      this.inset = new Insets(2, 10, 5, 10);
      this.setConstraints(0, 0, 1, 2, 0.0, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel31.add(this.OptionalPatchImage, this.cons);
      this.inset = new Insets(0, 10, 5, 10);
      this.setConstraints(1, 1, 2, 1, 0.1, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel31.add(this.JLabel21, this.cons);
      this.inset = new Insets(5, 10, 5, 20);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel31.add(this.JLabel3, this.cons);
      this.inset = new Insets(0, 90, 5, 0);
      this.setConstraints(2, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
      this.JPanel31.add(this.contextHelpButton, this.cons);
      this.inset = new Insets(0, 5, 0, 5);
      this.setConstraints(0, 1, 1, 1, 0.1, 0.1, 10, 1, this.inset, 0, 0);
      this.JPanel11.add(this.JPanel4, this.cons);
      this.JPanel4.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 60, 5, 60);
      this.setConstraints(0, 1, 1, 1, 0.3, 0.2, 11, 1, this.inset, 0, 10);
      this.JPanel4.add(this.scrollPane, this.cons);
      this.scrollPane.getViewport().add(this.JTable1);
      this.inset = new Insets(5, 60, 0, 0);
      this.setConstraints(0, 0, 1, 1, 0.0, 0.0, 18, 0, this.inset, 0, 0);
      this.JPanel4.add(this.JCheckBox1, this.cons);
      this.inset = new Insets(0, 5, 5, 5);
      this.setConstraints(0, 2, 1, 1, 0.1, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel11.add(this.JPanel1, this.cons);
      this.JPanel1.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 10, 2, 10);
      this.setConstraints(1, 2, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 4);
      this.JPanel1.add(this.descLabel, this.cons);
      this.inset = new Insets(7, 7, 0, 7);
      this.setConstraints(1, 3, 1, 1, 0.0, 0.0, 13, 0, this.inset, 0, 0);
      this.JPanel1.add(this.JButton1, this.cons);
      this.inset = new Insets(0, 0, 0, 0);
      this.setConstraints(0, 0, 2, 1, 0.0, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel1.add(this.JSeparator11, this.cons);
      this.inset = new Insets(5, 10, 0, 20);
      this.setConstraints(1, 1, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.descTitleLabel, this.cons);
      this.inset = new Insets(2, 10, 5, 10);
      this.setConstraints(0, 1, 1, 2, 0.0, 0.0, 10, 1, this.inset, 0, 0);
      this.JPanel1.add(this.InstallImage1, this.cons);
   }

   public void setUpConnections() {
      ContextScreen.JButton1_JTable1_conn JButton1_JTable1_conn1 = new ContextScreen.JButton1_JTable1_conn();
      this.JButton1.addActionListener(JButton1_JTable1_conn1);
      ContextScreen.JCheckBox1_JTable1_conn JCheckBox1_JTable1_conn1 = new ContextScreen.JCheckBox1_JTable1_conn();
      this.JCheckBox1.addItemListener(JCheckBox1_JTable1_conn1);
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

   public ContextScreen() {
      this.init();
   }

   public ContextScreen(Applet applet) {
      this.applet = applet;
      this.init();
   }

   @Override
   public void valueChanged(ListSelectionEvent e) {
      if (!e.getValueIsAdjusting()) {
         ListSelectionModel lsm = (ListSelectionModel)e.getSource();
         if (!lsm.isSelectionEmpty()) {
            int selectedRow = lsm.getMinSelectionIndex();
            NonEditableTableModel dtm = (NonEditableTableModel)this.JTable1.getModel();
            if (this.optionalContext != null) {
               String name = (String)dtm.getValueAt(selectedRow, 1);
               String desc = (String)this.optionalContext.get(name);
               if (desc != null) {
                  this.descTitleLabel.setText(resourceBundle.getString("Description of ") + name);
                  this.descLabel.setText(desc);
               } else {
                  this.descTitleLabel.setText(resourceBundle.getString("Description") + " ");
                  this.descLabel.setText("");
               }
            }
         }
      }
   }

   public void setOptionalContext(HashMap hash) {
      this.optionalContext = hash;
   }

   public void setContextTable(Hashtable table) {
      this.contextTable = table;
   }

   public void setPatchFilePath(String path) {
      this.patchPath = path;
   }

   private JDialog getDialog() {
      return (JDialog)this.getTopLevelAncestor();
   }

   private void contextReadmeActionPerformed() {
      this.JButton1.setEnabled(false);
      this.setCursor(new Cursor(3));
      int selected = this.JTable1.getSelectedRow();
      if (selected != -1) {
         ContextReadme read = new ContextReadme();
         String selContext = (String)this.JTable1.getValueAt(selected, 1);
         UpdateData updateData = (UpdateData)this.contextTable.get(selContext);
         String readmefilename = updateData.getContextReadme();
         String dirToUnzip = System.getProperty("user.dir");
         File checkFile = new File(dirToUnzip + File.separator + "patchtemp");
         String fileName = null;
         if (readmefilename.lastIndexOf("/") == -1 && readmefilename.lastIndexOf("\\") == -1) {
            fileName = readmefilename;
         } else if (readmefilename.startsWith(selContext)) {
            fileName = readmefilename.substring(selContext.length() + 1);
         }

         read.writeReadmeFile(checkFile, fileName, this.patchPath, readmefilename);
         read.displayReadme("patchtemp" + File.separator + fileName, this.getDialog(), selContext + " context");
      }

      this.JButton1.setEnabled(true);
      this.setCursor(new Cursor(0));
   }

   private void setHelpFiles() {
      this.scrollPane.setName("ContextScreen_Table_Button");
      this.JButton1.setName("ContextScreen_Readme_Button");
   }

   class JButton1_JTable1_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         new Thread(new Runnable() {
            @Override
            public void run() {
               ContextScreen.this.contextReadmeActionPerformed();
            }
         }, "ContextReadmeThread").start();
      }
   }

   class JCheckBox1_JTable1_conn implements ItemListener, Serializable {
      @Override
      public void itemStateChanged(ItemEvent arg0) {
         NonEditableTableModel dtm = (NonEditableTableModel)ContextScreen.this.JTable1.getModel();
         int count = dtm.getRowCount();
         int change = arg0.getStateChange();
         if (change == 1) {
            for (int i = 0; i < count; i++) {
               JCheckBox jcb = (JCheckBox)dtm.getValueAt(i, 0);
               jcb.setSelected(true);
            }

            ((InstallUI)ContextScreen.this.getDialog()).setCheckBoxCount(count);
         } else if (change == 2 && !((InstallUI)ContextScreen.this.getDialog()).getInnerCheckBoxState()) {
            for (int i = 0; i < count; i++) {
               JCheckBox jcb = (JCheckBox)dtm.getValueAt(i, 0);
               jcb.setSelected(false);
            }

            ((InstallUI)ContextScreen.this.getDialog()).setCheckBoxCount(0);
         }

         ((InstallUI)ContextScreen.this.getDialog()).setInnerCheckBoxState(false);
         ContextScreen.this.JTable1.repaint();
      }
   }
}
