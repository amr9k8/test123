package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateManagerUtil;
import java.applet.Applet;
import java.awt.BorderLayout;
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
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.io.File;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Properties;
import javax.swing.DefaultFocusManager;
import javax.swing.FocusManager;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;

public class UninstallUI extends JDialog implements WindowListener, ParameterChangeListener {
   private boolean initialized = false;
   private Applet applet = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   static BuilderResourceBundle resourceBundle = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel1 = null;
   JButton nextButton = null;
   JButton cancelButton = null;
   CardPanel CardPanel1 = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   private ArrayList list = null;
   private String confProductName = null;
   private String confProductVersion = null;
   private String confSubProductName = null;
   private JFrame frame = null;

   @Override
   public void setVisible(boolean bl) {
      if (bl) {
         this.init();
         this.start();
      } else {
         int state = UpdateManagerUtil.getRevertState();
         if (state == 1) {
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
         this.setSize(this.getPreferredSize().width + 455, this.getPreferredSize().height + 364);
         this.setTitle(resourceBundle.getString("Uninstall"));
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
            int state = UpdateManagerUtil.getRevertState();
            if (state != 1) {
               UninstallUI.this.setVisible(false);
               UninstallUI.this.dispose();
            }
         }
      });
      Assorted.positionTheWindow(this, "Center");

      try {
         this.nextButton.setHorizontalTextPosition(4);
         this.nextButton.setMnemonic(78);
         this.nextButton.setText(resourceBundle.getString("Finish"));
         this.nextButton.setPreferredSize(new Dimension(73, 27));
         this.nextButton.setMaximumSize(new Dimension(73, 27));
         this.nextButton.setMinimumSize(new Dimension(73, 27));
      } catch (Exception var4) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.nextButton, var4);
      }

      this.nextButton.setFont(UpdateManagerUtil.getFont());

      try {
         this.cancelButton.setHorizontalTextPosition(4);
         this.cancelButton.setText(resourceBundle.getString("Cancel"));
         this.cancelButton.setPreferredSize(new Dimension(73, 27));
         this.cancelButton.setMinimumSize(new Dimension(73, 27));
         this.cancelButton.setMaximumSize(new Dimension(73, 27));
      } catch (Exception var3) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.cancelButton, var3);
      }

      this.cancelButton.setFont(UpdateManagerUtil.getFont());

      try {
         String[] CardPanel1cardAndClassNames_array = new String[]{
            resourceBundle.getString("first=com.adventnet.tools.update.installer.RevertScreen"),
            resourceBundle.getString("second=com.adventnet.tools.update.installer.RevertProgress")
         };
         this.CardPanel1.setCardAndClassNames(CardPanel1cardAndClassNames_array);
      } catch (Exception var2) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.CardPanel1, var2);
      }

      this.cancelButton.setPreferredSize(new Dimension(this.cancelButton.getPreferredSize().width + 20, this.cancelButton.getPreferredSize().height + 0));
      this.nextButton.setPreferredSize(new Dimension(this.nextButton.getPreferredSize().width + 20, this.nextButton.getPreferredSize().height + 0));
      this.initProperty();
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.JPanel1 = new JPanel();
      this.nextButton = new JButton();
      this.cancelButton = new JButton();
      this.CardPanel1 = new CardPanel(this.applet);
      this.initializeParameters();
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(0, 1, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.Top.add(this.JPanel1, this.cons);
      this.JPanel1.setLayout(new FlowLayout(1, 5, 5));
      this.JPanel1.add(this.nextButton);
      this.JPanel1.add(this.cancelButton);
      this.inset = new Insets(0, 0, 0, 0);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.CardPanel1, this.cons);
   }

   public void setUpConnections() {
      UninstallUI.nextButton_CardPanel1_conn nextButton_CardPanel1_conn1 = new UninstallUI.nextButton_CardPanel1_conn();
      this.nextButton.addActionListener(nextButton_CardPanel1_conn1);
      UninstallUI.cancelButton_cancelButton_conn cancelButton_cancelButton_conn1 = new UninstallUI.cancelButton_cancelButton_conn();
      this.cancelButton.addActionListener(cancelButton_cancelButton_conn1);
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

   public UninstallUI() {
      this.pack();
      this.addWinListenerWithEscSupport();
   }

   public UninstallUI(Applet applet) {
      this.applet = applet;
      this.pack();
      this.setDefaultCloseOperation(2);
      this.addWinListenerWithEscSupport();
   }

   public UninstallUI(JFrame owner, ArrayList list, String confProductName, String confProductVersion, String confSubProductName) {
      super((Frame)owner);
      this.frame = owner;
      this.confProductName = confProductName;
      this.confProductVersion = confProductVersion;
      this.confSubProductName = confSubProductName;
      this.list = list;
      this.pack();
      this.addWinListenerWithEscSupport();
   }

   private void initProperty() {
      this.nextButton.setText(resourceBundle.getString("Finish"));
      this.nextButton.setMnemonic('F');
      RevertScreen rvScreen = (RevertScreen)this.CardPanel1.getCard("first");
      if (!this.list.isEmpty()) {
         int size = this.list.size();
         String versionName = (String)this.list.get(size - 1);
         String displayName = UpdateManagerUtil.getDisplayVersionName(versionName);
         rvScreen.uninstallLabel
            .setText(
               resourceBundle.getString("Note that Service Pack ")
                  + displayName
                  + " "
                  + resourceBundle.getString(
                     "and its dependent (as shown below) will be automatically removed after uninstallation.If you donot want to proceed click 'Cancel' button."
                  )
            );
         DefaultMutableTreeNode dmt = this.getTreeNodes(this.list);
         rvScreen.versionTree.setModel(new DefaultTreeModel(dmt));
         rvScreen.expandTree();
         this.CardPanel1.showCard("first");
      }
   }

   private DefaultMutableTreeNode getTreeNodes(ArrayList list) {
      DefaultMutableTreeNode dmt = null;

      try {
         String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
         String specsPath = dirToUnzip + File.separator + "Patch" + File.separator + "specs.xml";
         File specFile = new File(specsPath);
         if (!specFile.exists()) {
            return null;
         }

         VersionProfile vProfile = VersionProfile.getInstance();
         vProfile.readDocument(specsPath, false, false);
         int size = list.size();
         dmt = new DefaultMutableTreeNode("Service Pack");

         for (int i = size; i > 0; i--) {
            String versionName = (String)list.get(i - 1);
            String displayName = vProfile.getTheAdditionalDetail(versionName, "DisplayName");
            if (displayName == null || displayName.trim().equals("")) {
               displayName = versionName;
            }

            DefaultMutableTreeNode versionNode = new DefaultMutableTreeNode(displayName);
            String[] contextArray = vProfile.getTheContext(versionName);
            if (contextArray != null) {
               for (String contextName : contextArray) {
                  if (!contextName.equals(this.confSubProductName)) {
                     DefaultMutableTreeNode contextNode = new DefaultMutableTreeNode(contextName);
                     versionNode.add(contextNode);
                  }
               }
            }

            dmt.add(versionNode);
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return dmt;
   }

   private void disableButtons(boolean bool) {
      this.nextButton.setEnabled(false);
      this.cancelButton.setEnabled(bool);
   }

   public void setDefaultCursor() {
      this.disableButtons(true);
      this.setCursor(new Cursor(0));
   }

   public void updateTheVersion(boolean bool) {
      ((UpdateManagerUI)this.frame).getVersionInfo();
      this.setCursor(new Cursor(0));
      this.disableButtons(true);
      DefaultFocusManager fm = (DefaultFocusManager)FocusManager.getCurrentManager();
      fm.focusNextComponent(this.nextButton);
      if (bool) {
         this.setVisible(false);
      }
   }

   public void addWinListenerWithEscSupport() {
      this.setDefaultCloseOperation(0);
      this.addWindowListener(this);
      KeyStroke escStroke = KeyStroke.getKeyStroke(27, 0);
      this.getRootPane().registerKeyboardAction(new UninstallUI.EscListenerClass(), " ", escStroke, 2);
   }

   private void closingOperation() {
      int state = UpdateManagerUtil.getRevertState();
      if (state != 1) {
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

   public JDialog getDialog() {
      return this;
   }

   public class EscListenerClass implements ActionListener {
      @Override
      public void actionPerformed(ActionEvent aEvtArg) {
         UninstallUI.this.closingOperation();
         UninstallUI.this.windowClosing(new WindowEvent(UninstallUI.this, 201));
      }
   }

   class cancelButton_cancelButton_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         UninstallUI.this.setVisible(false);
      }
   }

   class nextButton_CardPanel1_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         String cardName = UninstallUI.this.CardPanel1.getSelectedCardName();
         if (cardName.equals("first")) {
            UpdateManagerUtil.setParent(UninstallUI.this.getDialog());
            UninstallUI.this.setCursor(new Cursor(3));
            UninstallUI.this.cancelButton.setText(UninstallUI.resourceBundle.getString("Close"));
            UninstallUI.this.cancelButton.setMnemonic('C');
            UninstallUI.this.disableButtons(false);
            UninstallUI.this.CardPanel1.showCard("second");
            String dirToUnzip = UpdateManagerUtil.getHomeDirectory();
            Common common = new Common(dirToUnzip, "", true, UninstallUI.this.confProductName);
            Revert revert = new Revert(common, UninstallUI.this.list, true, UninstallUI.this.frame);
            Thread revertThread = new Thread(revert);
            revertThread.start();
         }
      }
   }
}
