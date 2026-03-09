package com.manageengine.ads.fw.db.changedb;

import com.adventnet.mfw.logging.LoggerUtil;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import com.zoho.net.handshake.HandShakeUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.lang.reflect.Method;
import java.net.URI;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.Vector;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.JWindow;
import javax.swing.ListCellRenderer;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.event.HyperlinkEvent.EventType;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChangeDBServerGUI extends JFrame {
   private String alertTitle = null;
   private HashMap dbDetMap = null;
   private static final int MYTHREADS = 10;
   private static boolean migrateData = true;
   private static boolean isMSSQLSSLConnection = false;
   private static boolean showDropdown = false;
   private static Logger log = Logger.getLogger("ADSLogger");
   private static ADSResourceBundle rb = null;
   private static Object standAlonePersObj = null;
   public static boolean isBundled = false;
   public static boolean loading = false;
   private static boolean isWindows = CommonUtil.isWindows();
   JSONArray productsList = ChangeDBHandler.getChangeDBProducts();
   private JComboBox serverType;
   private JComboBox sqlinstance;
   private JLabel sqlinstancelabel;
   private JLabel serverTypeLabel;
   private JLabel productLabel;
   private JLabel addressLabel;
   private JLabel authtypelabel;
   private JLabel[] dblabel;
   private JLabel domainlabel;
   private JLabel portlabel;
   private JLabel userLabel;
   private JLabel pwdlabel;
   private JLabel superPwdlabel;
   private JPasswordField password;
   private JPasswordField superPassword;
   private JTextField serverAddress;
   private JTextField[] database;
   private JRadioButton winauthtype;
   private JRadioButton sqlauthtype;
   private JTextField domainName;
   private JTextField userName;
   private JTextField port;
   private JLabel dummyField;
   private JButton cancelButton;
   private JButton testButton;
   private JButton saveButton;
   private JButton openButton;
   private JButton openButton1;
   private JPanel jPanel1;
   private JPanel panel1;
   private JPanel jpanel;
   private JPanel radioPanel;
   private ChangeDBServerGUI.CheckComboStore[] stores;
   private JCheckBox migrate;
   private JLabel migrateLabel;
   private JCheckBox sslconnection;
   private JLabel pwdEmptyLabel;
   private JLabel[] dbProdLabel;
   private JPanel westPanel;
   private JPanel centerPanel;
   private JPanel eastPanel;
   private JWindow loadingScreen;
   private ChangeDBServerGUI self = this;

   public ChangeDBServerGUI() throws Exception {
      try {
         this.jPanel1 = new JPanel();
         this.dbDetMap = ChangeDBServer.getDBDetails(ChangeDBServer.getActiveDB());
         this.alertTitle = CommonUtil.getProductDisplayName() + " - " + rb.getString("ads.system.changedb.changedb_error");
         this.initComponents();
         System.setProperty("concurrent.tablecreation", "false");
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   private void initComponents() throws Exception {
      this.serverTypeLabel = new JLabel();
      this.serverType = new JComboBox();
      this.productLabel = new JLabel();
      this.sqlinstance = new JComboBox();
      this.sqlinstancelabel = new JLabel();
      this.addressLabel = new JLabel();
      this.serverAddress = new JTextField();
      this.port = new JTextField();
      this.authtypelabel = new JLabel();
      this.dblabel = new JLabel[this.productsList.length()];
      this.domainlabel = new JLabel();
      this.portlabel = new JLabel();
      this.winauthtype = new JRadioButton();
      this.sqlauthtype = new JRadioButton();
      this.database = new JTextField[this.productsList.length()];
      this.domainName = new JTextField();
      this.userLabel = new JLabel();
      this.userName = new JTextField();
      this.pwdlabel = new JLabel();
      this.superPwdlabel = new JLabel();
      this.password = new JPasswordField();
      this.superPassword = new JPasswordField();
      this.loadingScreen = new JWindow((Frame)this);
      this.cancelButton = new JButton() {
         @Override
         protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D)g.create();
            g2.setPaint(new GradientPaint(new Point(0, 0), this.getBackground(), new Point(0, this.getHeight() / 3), Color.WHITE));
            g2.fillRect(0, 0, this.getWidth(), this.getHeight() / 3);
            g2.setPaint(new GradientPaint(new Point(0, this.getHeight() / 3), Color.WHITE, new Point(0, this.getHeight()), this.getBackground()));
            g2.fillRect(0, this.getHeight() / 3, this.getWidth(), this.getHeight());
            g2.dispose();
            super.paintComponent(g);
         }
      };
      this.cancelButton.setContentAreaFilled(false);
      this.cancelButton.setBackground(new Color(192, 192, 192));
      this.testButton = new JButton();
      this.saveButton = new JButton();
      this.openButton = new JButton();
      this.openButton1 = new JButton();
      this.dummyField = new JLabel();
      this.migrate = new JCheckBox();
      this.migrate.setSelected(true);
      this.migrateLabel = new JLabel();
      this.sslconnection = new JCheckBox();
      this.dbProdLabel = new JLabel[this.productsList.length()];
      this.panel1 = new JPanel();
      this.jpanel = new JPanel();
      this.pwdEmptyLabel = new JLabel();
      this.radioPanel = new JPanel();

      for (int i = 0; i < this.productsList.length(); i++) {
         this.dblabel[i] = new JLabel();
         this.database[i] = new JTextField();
         this.dbProdLabel[i] = new JLabel();
      }

      this.setDefaultCloseOperation(3);
      JLayeredPane jlayeredpane = new JLayeredPane();
      this.setContentPane(jlayeredpane);
      this.serverTypeLabel.setText(rb.getString("ads.system.changedb.server_type"));
      jlayeredpane.add(this.serverTypeLabel, 0);
      this.serverTypeLabel.setBounds(40, 50, 100, 20);
      this.dummyField.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
      this.productLabel.setText(rb.getString("ads.system.changedb.select_product"));
      jlayeredpane.add(this.productLabel, 0);
      this.productLabel.setBounds(40, 20, 100, 20);
      int count = 0;
      if (showDropdown) {
         for (int i = 0; i < this.productsList.length(); i++) {
            JSONObject currentProduct = this.productsList.getJSONObject(i);
            Long prodId = currentProduct.getLong("PRODUCT_ID");
            String productName = currentProduct.optString("PRODUCT_NAME", null);
            log.info("product id : " + prodId);
            if (productName.equalsIgnoreCase(CommonUtil.getProductName())
               || ChangeDBHandler.isProductIntegrated(prodId, currentProduct.optString("DATABASE_NAME", null))) {
               count++;
               currentProduct.put("IS_INTEGRATED", true);
            }
         }

         this.stores = new ChangeDBServerGUI.CheckComboStore[count];
         count = 0;

         for (int j = 0; j < this.productsList.length(); j++) {
            JSONObject currentProduct = this.productsList.getJSONObject(j);
            boolean isIntegrated = currentProduct.getBoolean("IS_INTEGRATED");
            if (isIntegrated) {
               this.stores[count] = new ChangeDBServerGUI.CheckComboStore(
                  currentProduct.optString("DISPLAY_NAME", null), currentProduct.getBoolean("IS_ENABLED")
               );
               count++;
            }
         }
      }

      if (!CommonUtil.isParentProduct() || !showDropdown) {
         this.stores = new ChangeDBServerGUI.CheckComboStore[this.productsList.length()];

         for (int jx = 0; jx < this.productsList.length(); jx++) {
            JSONObject currentProduct = this.productsList.getJSONObject(jx);
            this.stores[jx] = new ChangeDBServerGUI.CheckComboStore(currentProduct.optString("DISPLAY_NAME", null), currentProduct.getBoolean("IS_ENABLED"));
         }
      }

      JComboBox jcombobox = new JComboBox<>(this.stores);
      jcombobox.setRenderer(new ChangeDBServerGUI.CheckComboRenderer());
      jcombobox.addActionListener(
         new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent actionevent) {
               JComboBox jcombobox1 = (JComboBox)actionevent.getSource();
               Dimension dimension1 = ChangeDBServerGUI.this.panel1.getPreferredSize();
               int height1 = dimension1.height;
               if (jcombobox1.getSelectedItem() != null) {
                  ChangeDBServerGUI.CheckComboStore checkcombostore = (ChangeDBServerGUI.CheckComboStore)jcombobox1.getSelectedItem();
                  ChangeDBServerGUI.CheckComboRenderer checkcomborenderer = (ChangeDBServerGUI.CheckComboRenderer)jcombobox1.getRenderer();
                  checkcomborenderer.checkBox.setSelected(checkcombostore.state = !checkcombostore.state);
                  int i2 = ChangeDBHandler.getProductIndex(ChangeDBServerGUI.this.productsList, checkcombostore.id);
                  if (checkcombostore.state) {
                     ChangeDBServerGUI.this.dummyField.setText(ChangeDBServerGUI.this.dummyField.getText() + ", " + checkcombostore.id.toString());
                     ChangeDBServerGUI.this.database[i2].setVisible(true);
                     ChangeDBServerGUI.this.dbProdLabel[i2].setVisible(true);
                  } else {
                     ChangeDBServerGUI.this.dummyField.setText(ChangeDBServerGUI.this.dummyField.getText().replace(checkcombostore.id, ""));
                     ChangeDBServerGUI.this.database[i2].setVisible(false);
                     ChangeDBServerGUI.this.dbProdLabel[i2].setVisible(false);
                  }

                  ChangeDBServerGUI.this.dummyField.setText(ChangeDBServerGUI.this.dummyField.getText().replaceAll("^, |, $", ""));
                  ChangeDBServerGUI.this.dummyField.setText(ChangeDBServerGUI.this.dummyField.getText().replace(", , ", ", "));
                  if (ChangeDBServerGUI.this.dummyField.getText().equalsIgnoreCase("")) {
                     jcombobox1.setSelectedIndex(0);
                     ChangeDBServerGUI.CheckComboStore checkcombostore1 = (ChangeDBServerGUI.CheckComboStore)jcombobox1.getSelectedItem();
                     ChangeDBServerGUI.this.dummyField.setText(checkcombostore1.id);
                     ChangeDBServerGUI.CheckComboRenderer checkcomborenderer1 = (ChangeDBServerGUI.CheckComboRenderer)jcombobox1.getRenderer();
                     checkcomborenderer1.checkBox.setSelected(checkcombostore1.state = !checkcombostore1.state);
                     ChangeDBServerGUI.this.database[0].setVisible(true);
                     ChangeDBServerGUI.this.dblabel[0].setVisible(true);
                     ChangeDBServerGUI.this.dbProdLabel[0].setVisible(true);
                  }
               } else {
                  ChangeDBServerGUI.CheckComboStore checkcombostorex = (ChangeDBServerGUI.CheckComboStore)jcombobox1.getItemAt(0);
                  ChangeDBServerGUI.CheckComboRenderer checkcomborenderer1 = (ChangeDBServerGUI.CheckComboRenderer)jcombobox1.getRenderer();
                  checkcomborenderer1.checkBox.setSelected(checkcombostorex.state = !checkcombostorex.state);
               }

               dimension1 = ChangeDBServerGUI.this.panel1.getPreferredSize();
               int height2 = dimension1.height;
               ChangeDBServerGUI.this.panel1.setSize(new Dimension(280, height2));
               ChangeDBServerGUI.this.jpanel
                  .setLocation(
                     (int)ChangeDBServerGUI.this.jpanel.getLocation().getX(), (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + (height2 - height1)
                  );
               ChangeDBServerGUI.this.saveButton
                  .setLocation(70, (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20);
               ChangeDBServerGUI.this.testButton
                  .setLocation(
                     80 + ChangeDBServerGUI.this.saveButton.getPreferredSize().width,
                     (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20
                  );
               ChangeDBServerGUI.this.cancelButton
                  .setLocation(
                     90 + ChangeDBServerGUI.this.saveButton.getPreferredSize().width + ChangeDBServerGUI.this.testButton.getPreferredSize().width,
                     (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20
                  );
               ChangeDBServerGUI.this.jPanel1
                  .setSize(
                     new Dimension(
                        463, (int)Math.round(ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height) + 40
                     )
                  );
               ChangeDBServerGUI.this.setSize(
                  new Dimension(
                     480, (int)Math.round(ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height) + 120
                  )
               );
            }
         }
      );
      jlayeredpane.add(jcombobox, 0);
      jcombobox.setBounds(180, 20, 180, 24);
      this.dummyField.setText(CommonUtil.getProductDisplayName());
      jlayeredpane.add(this.dummyField, new Integer(1));
      this.dummyField.setBounds(182, 22, 157, 20);
      this.dummyField.setOpaque(true);
      if (!CommonUtil.isParentProduct() || !showDropdown) {
         int ix;
         for (ix = 0; ix < this.productsList.length(); ix++) {
            JSONObject currentProduct = this.productsList.getJSONObject(ix);
            String productName = currentProduct.optString("PRODUCT_NAME", null);
            if (CommonUtil.getProductName().equalsIgnoreCase(productName)) {
               break;
            }
         }

         jcombobox.setSelectedIndex(-1);
         jcombobox.setSelectedIndex(ix);
         this.productLabel.setVisible(false);
         this.dummyField.setVisible(false);
         jcombobox.setVisible(false);
      }

      ArrayList arraylist = new ArrayList();
      if ("mysql".equals(ChangeDBServer.getActiveDB())) {
         arraylist.add("MySQL Server");
      }

      arraylist.add("PostgreSQL Server");
      if (isWindows) {
         arraylist.add("MSSQL Server");
      }

      if (("mysql".equals(ChangeDBServer.getActiveDB()) || !DBUtil.isBuiltInDB())
         && CommonUtil.getProductParamBooleanValue(CommonUtil.getProductId(), "IS_BUNDLED_MIGRATION_ENABLED")
         && !ChangeDBServerConsoleGUI.isAllowToConfigureExistingDB()) {
         arraylist.add("Bundled PostgresSQL Server");
      }

      int k = arraylist.size();
      String[] as = new String[k];

      for (int l = 0; l < k; l++) {
         as[l] = (String)arraylist.get(l);
      }

      this.serverType.setModel(new DefaultComboBoxModel<>(as));
      jlayeredpane.add(this.serverType, 0);
      this.serverType.setBounds(180, 50, 180, 24);
      this.serverType.addItemListener(new ItemListener() {
         @Override
         public void itemStateChanged(ItemEvent event) {
            JComboBox comboBox = (JComboBox)event.getSource();
            Object item = event.getItem();
            String stype = item.toString();

            try {
               if (event.getStateChange() == 1) {
                  ChangeDBServerGUI.this.serverAddress.setText("");
                  ChangeDBServerGUI.this.port.setText("");
                  ChangeDBServerGUI.this.userName.setText("");
                  ChangeDBServerGUI.this.password.setText("");
                  if ("MSSQL Server".equals(stype)) {
                     String alertMsg = ChangeDBHandler.checkBCPFiles();
                     if (!"BCP OK".equals(alertMsg)) {
                        ChangeDBServerGUI.log.info(alertMsg);
                        JOptionPane.showMessageDialog(null, alertMsg, ChangeDBServerGUI.this.alertTitle, 2);
                        ChangeDBServerGUI.this.toFront();
                        if (alertMsg.indexOf("SQL Native Client") != -1) {
                           Runtime.getRuntime().exec("rundll32 url.dll,FileProtocolHandler " + CommonUtil.getProductParamValue("MIGRATE_HELP_LINK"));
                           ChangeDBServerGUI.this.serverType.setSelectedItem("PostgreSQL Server");
                        } else {
                           ChangeDBServerGUI.this.serverType.setSelectedItem("PostgreSQL Server");
                        }
                     } else {
                        ChangeDBServerGUI.this.callMSSQLUI();
                     }
                  } else if (stype.equalsIgnoreCase("Mysql Server")) {
                     ChangeDBServerGUI.this.callMYSQLUI();
                  } else if (stype.equalsIgnoreCase("Bundled PostgresSQL Server")) {
                     ChangeDBServerGUI.this.callBUNDLEDPGSQLUI();
                  } else if (stype.equalsIgnoreCase("PostgreSQL Server")) {
                     ChangeDBServerGUI.this.callPGSQLUI();
                  }
               }
            } catch (Exception var6) {
               var6.printStackTrace();
            }
         }
      });
      HashMap hash = null;
      String stype = "mssql";

      try {
         stype = ChangeDBServer.getActiveDB();
         if ("mysql".equals(stype)) {
            stype = "Mysql Server";
            this.sqlinstance.setVisible(false);
            this.sqlinstancelabel.setVisible(false);
            this.serverType.setSelectedItem(stype);
            this.callMYSQLUI();
         } else if ("mssql".equals(stype)) {
            stype = "MSSQL Server";
            this.sqlinstance.setVisible(true);
            this.sqlinstancelabel.setVisible(true);
            this.serverType.setSelectedItem(stype);
            this.callMSSQLUI();
         } else if (stype.equals("postgres")) {
            stype = "PostgreSQL Server";
            this.sqlinstance.setVisible(false);
            this.sqlinstancelabel.setVisible(false);
            this.serverType.setSelectedItem(stype);
            this.callPGSQLUI();
         }

         this.serverType.setEditable(false);
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      this.addressLabel.setText(rb.getString("ads.system.changedb.host_name"));
      jlayeredpane.add(this.addressLabel, 0);
      this.addressLabel.setBounds(40, 90, 110, 15);
      if (this.serverAddress.getText().equals("")) {
         this.serverAddress.setText("");
      }

      jlayeredpane.add(this.serverAddress, 0);
      this.serverAddress.setBounds(180, 90, 180, 19);
      this.serverAddress
         .addFocusListener(
            new FocusAdapter() {
               @Override
               public void focusLost(FocusEvent evt) {
                  JButton sourceButton = null;
                  String source = evt.getOppositeComponent().toString();
                  if (source.contains("JButton")) {
                     sourceButton = (JButton)evt.getOppositeComponent();
                  }

                  if (sourceButton == null || !sourceButton.getText().equalsIgnoreCase("Change") && !sourceButton.getText().equalsIgnoreCase("Test Connection")
                     )
                   {
                     String stypex = ChangeDBServerGUI.this.serverType.getSelectedItem().toString();
                     if ("MSSQL Server".equals(stypex)) {
                        ChangeDBServerGUI.this.sqlinstance
                           .setModel(new DefaultComboBoxModel<>(ChangeDBServerGUI.this.getNamedInstance(ChangeDBServerGUI.this.serverAddress.getText())));
                        if (ChangeDBServerGUI.this.sqlinstance.getSelectedItem() != null) {
                           String instance_details = ChangeDBServerGUI.this.sqlinstance.getSelectedItem().toString();
                           String[] values = instance_details.split(";");
                           ChangeDBServerGUI.this.serverAddress.setText(values[0]);
                           if (values.length > 2) {
                              ChangeDBServerGUI.this.port.setText(values[2]);
                           }
                        }
                     }
                  }
               }
            }
         );
      jlayeredpane.add(this.portlabel, 0);
      this.portlabel.setText(rb.getString("ads.system.changedb.port"));
      this.portlabel.setBounds(40, 120, 110, 15);
      jlayeredpane.add(this.port, 0);
      this.port.setBounds(180, 120, 180, 19);
      jlayeredpane.add(this.sqlinstancelabel, 0);
      this.sqlinstancelabel.setText(rb.getString("ads.system.changedb.select_server_instances"));
      this.sqlinstancelabel.setBounds(40, 150, 420, 24);
      jlayeredpane.add(this.sqlinstance, 0);
      this.sqlinstance.setBounds(180, 150, 260, 24);
      if ("MSSQL Server".equals(stype) && this.serverAddress.getText() != null) {
         Object[] serverName = this.getNamedInstance(this.serverAddress.getText());
         if (this.port.getText() != "") {
            ArrayList<Object> serverNameList = new ArrayList<>();
            ArrayList<Object> tempList = new ArrayList<>();

            for (int ix = 0; ix < serverName.length; ix++) {
               String[] serverNameValues = String.valueOf(serverName[ix]).split(";");
               if (serverNameValues.length > 2 && Integer.parseInt(serverNameValues[2]) == Integer.parseInt(this.port.getText())) {
                  serverNameList.add(serverName[ix]);
               } else {
                  tempList.add(serverName[ix]);
               }
            }

            serverNameList.addAll(tempList);
            this.sqlinstance.setModel(new DefaultComboBoxModel<>(serverNameList.toArray()));
            this.dbDetMap.put("SERVERINSTANCE", serverNameList);
         } else {
            this.sqlinstance.setModel(new DefaultComboBoxModel<>(serverName));
         }
      }

      this.sqlinstance.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            String instance_details = ChangeDBServerGUI.this.sqlinstance.getSelectedItem().toString();
            String[] values = instance_details.split(";");
            ChangeDBServerGUI.this.serverAddress.setText(values[0]);
            if (values.length > 2) {
               ChangeDBServerGUI.this.port.setText(values[2]);
            }
         }
      });
      int inc = 0;
      if ("MSSQL Server".equals(stype)) {
         try {
            String alertMsg = ChangeDBHandler.checkBCPFiles();
            if (!"BCP OK".equals(alertMsg)) {
               inc = 50;
            } else {
               inc = 50;
            }
         } catch (Exception var18) {
            var18.printStackTrace();
         }
      }

      this.dblabel[0].setText(rb.getString("ads.system.changedb.database_name"));
      this.dblabel[0].setBounds(40, 160 + inc, 110, 15);
      jlayeredpane.add(this.dblabel[0], 0);
      this.panel1.setLayout(new GridBagLayout());
      GridBagConstraints gridbagconstraints = new GridBagConstraints();
      gridbagconstraints.anchor = 21;
      gridbagconstraints.weightx = gridbagconstraints.weighty = 1.0;
      gridbagconstraints.insets = new Insets(5, 0, 6, 0);
      gridbagconstraints.gridwidth = 1;

      for (int ixx = 0; ixx < this.productsList.length(); ixx++) {
         JSONObject currentProduct = this.productsList.getJSONObject(ixx);
         this.database[ixx].setEditable(true);
         this.database[ixx].setText(currentProduct.optString("DATABASE_NAME", null));
         this.database[ixx].setPreferredSize(new Dimension(150, 19));
         this.database[ixx].setMinimumSize(new Dimension(150, 19));
         gridbagconstraints.gridx = 0;
         gridbagconstraints.gridy = ixx;
         this.panel1.add(this.database[ixx], gridbagconstraints);
         gridbagconstraints.gridx = 1;
         gridbagconstraints.gridy = ixx;
         if (CommonUtil.isSameProduct(CommonUtil.getProductName())) {
            String productTagName = currentProduct.optString("TAG_NAME", null);
            this.dbProdLabel[ixx].setText(productTagName);
            this.dbProdLabel[ixx].setForeground(Color.gray);
            this.panel1.add(this.dbProdLabel[ixx], gridbagconstraints);
         }

         String productName = currentProduct.optString("PRODUCT_NAME", null);
         if (!CommonUtil.getProductName().equalsIgnoreCase(productName)) {
            this.database[ixx].setVisible(false);
            this.dbProdLabel[ixx].setVisible(false);
         }
      }

      this.panel1.setLocation(180, 150 + inc);
      Dimension dimension = this.panel1.getPreferredSize();
      int l1 = dimension.height;
      this.panel1.setSize(new Dimension(280, l1));
      jlayeredpane.add(this.panel1, 0);
      this.jpanel.setLayout(new BorderLayout());
      this.westPanel = new JPanel();
      this.centerPanel = new JPanel();
      this.eastPanel = new JPanel();
      Border margin = new EmptyBorder(7, 0, 10, 0);
      this.westPanel.setLayout(new BoxLayout(this.westPanel, 1));
      this.authtypelabel.setText(rb.getString("ads.system.changedb.authentication"));
      this.authtypelabel.setBorder(new CompoundBorder(this.authtypelabel.getBorder(), margin));
      this.westPanel.add(this.authtypelabel);
      this.domainlabel.setText(rb.getString("ads.system.changedb.domain_name"));
      this.domainlabel.setBorder(new CompoundBorder(this.domainlabel.getBorder(), margin));
      this.westPanel.add(this.domainlabel);
      this.userLabel.setText(rb.getString("ads.system.changedb.user_name"));
      this.userLabel.setBorder(new CompoundBorder(this.userLabel.getBorder(), margin));
      this.westPanel.add(this.userLabel);
      this.pwdlabel.setText(rb.getString("ads.system.changedb.password"));
      this.pwdlabel.setBorder(new CompoundBorder(this.pwdlabel.getBorder(), margin));
      this.westPanel.add(this.pwdlabel);
      this.superPwdlabel.setText(rb.getString("ads.system.changedb.super_user_password"));
      this.superPwdlabel.setBorder(new CompoundBorder(this.superPwdlabel.getBorder(), margin));
      this.westPanel.add(this.superPwdlabel);
      this.eastPanel.setLayout(new GridBagLayout());
      this.winauthtype.setText(rb.getString("ads.system.changedb.win_auth"));
      this.sqlauthtype.setText(rb.getString("ads.system.changedb.sql_server_auth"));
      this.radioPanel.setLayout(new FlowLayout(0, 0, 0));
      ButtonGroup group = new ButtonGroup();
      group.add(this.winauthtype);
      group.add(this.sqlauthtype);
      this.radioPanel.add(this.winauthtype);
      this.radioPanel.add(this.sqlauthtype);
      gridbagconstraints.gridx = 0;
      gridbagconstraints.gridy = 0;
      gridbagconstraints.gridwidth = 2;
      this.eastPanel.add(this.radioPanel, gridbagconstraints);
      gridbagconstraints.gridx = 0;
      gridbagconstraints.gridy = 1;
      gridbagconstraints.gridwidth = 2;
      this.domainName.setPreferredSize(new Dimension(180, 19));
      this.domainName.setMinimumSize(new Dimension(180, 19));
      this.eastPanel.add(this.domainName, gridbagconstraints);
      this.winauthtype
         .addActionListener(
            new ActionListener() {
               @Override
               public void actionPerformed(ActionEvent evt) {
                  ChangeDBServerGUI.this.sqlauthtype.setSelected(false);
                  ChangeDBServerGUI.this.domainlabel.setVisible(true);
                  ChangeDBServerGUI.this.domainName.setVisible(true);
                  ChangeDBServerGUI.this.userLabel.setVisible(true);
                  ChangeDBServerGUI.this.userName.setVisible(true);
                  ChangeDBServerGUI.this.pwdlabel.setVisible(true);
                  ChangeDBServerGUI.this.password.setVisible(true);
                  ChangeDBServerGUI.this.pwdEmptyLabel.setVisible(true);
                  ChangeDBServerGUI.this.domainName.setText("");
                  ChangeDBServerGUI.this.userName.setText("");
                  ChangeDBServerGUI.this.password.setText("");
                  ChangeDBServerGUI.this.jpanel.setSize(new Dimension(389, ChangeDBServerGUI.this.jpanel.getPreferredSize().height));
                  ChangeDBServerGUI.this.saveButton
                     .setLocation(70, (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20);
                  ChangeDBServerGUI.this.testButton
                     .setLocation(
                        80 + ChangeDBServerGUI.this.saveButton.getPreferredSize().width,
                        (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20
                     );
                  ChangeDBServerGUI.this.cancelButton
                     .setLocation(
                        90 + ChangeDBServerGUI.this.saveButton.getPreferredSize().width + ChangeDBServerGUI.this.testButton.getPreferredSize().width,
                        (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20
                     );
                  ChangeDBServerGUI.this.jPanel1
                     .setSize(
                        new Dimension(
                           463,
                           (int)Math.round(ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height) + 40
                        )
                     );
                  ChangeDBServerGUI.this.self
                     .setSize(
                        new Dimension(
                           480,
                           (int)Math.round(ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height) + 120
                        )
                     );
                  ChangeDBServerGUI.this.eastPanel.setBorder(new EmptyBorder(0, 0, 0, 70));
               }
            }
         );
      this.sqlauthtype
         .addActionListener(
            new ActionListener() {
               @Override
               public void actionPerformed(ActionEvent evt) {
                  ChangeDBServerGUI.this.winauthtype.setSelected(false);
                  ChangeDBServerGUI.this.domainlabel.setVisible(false);
                  ChangeDBServerGUI.this.domainName.setVisible(false);
                  ChangeDBServerGUI.this.userLabel.setVisible(true);
                  ChangeDBServerGUI.this.userName.setVisible(true);
                  ChangeDBServerGUI.this.pwdlabel.setVisible(true);
                  ChangeDBServerGUI.this.pwdEmptyLabel.setVisible(true);
                  ChangeDBServerGUI.this.password.setVisible(true);
                  ChangeDBServerGUI.this.userName.setText("");
                  ChangeDBServerGUI.this.password.setText("");
                  ChangeDBServerGUI.this.jpanel.setSize(new Dimension(389, ChangeDBServerGUI.this.jpanel.getPreferredSize().height));
                  ChangeDBServerGUI.this.saveButton
                     .setLocation(70, (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20);
                  ChangeDBServerGUI.this.testButton
                     .setLocation(
                        80 + ChangeDBServerGUI.this.saveButton.getPreferredSize().width,
                        (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20
                     );
                  ChangeDBServerGUI.this.cancelButton
                     .setLocation(
                        90 + ChangeDBServerGUI.this.saveButton.getPreferredSize().width + ChangeDBServerGUI.this.testButton.getPreferredSize().width,
                        (int)ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height + 20
                     );
                  ChangeDBServerGUI.this.jPanel1
                     .setSize(
                        new Dimension(
                           463,
                           (int)Math.round(ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height) + 40
                        )
                     );
                  ChangeDBServerGUI.this.self
                     .setSize(
                        new Dimension(
                           480,
                           (int)Math.round(ChangeDBServerGUI.this.jpanel.getLocation().getY() + ChangeDBServerGUI.this.jpanel.getPreferredSize().height) + 120
                        )
                     );
                  ChangeDBServerGUI.this.eastPanel.setBorder(new EmptyBorder(0, 0, 0, 70));
               }
            }
         );
      gridbagconstraints.gridx = 0;
      gridbagconstraints.gridy = 2;
      gridbagconstraints.gridwidth = 2;
      this.userName.setPreferredSize(new Dimension(180, 19));
      this.eastPanel.add(this.userName, gridbagconstraints);
      gridbagconstraints.gridx = 0;
      gridbagconstraints.gridy = 3;
      gridbagconstraints.gridwidth = 2;
      this.password.setPreferredSize(new Dimension(180, 19));
      this.eastPanel.add(this.password, gridbagconstraints);
      this.superPassword.setPreferredSize(new Dimension(130, 19));
      this.eastPanel.add(this.superPassword, gridbagconstraints);
      gridbagconstraints.gridx = 0;
      gridbagconstraints.gridy = 4;
      gridbagconstraints.gridwidth = 2;
      this.sslconnection.setBorder(BorderFactory.createLineBorder(Color.blue));
      this.winauthtype.setBorder(BorderFactory.createLineBorder(Color.blue));
      this.sslconnection.setText(rb.getString("ads.system.changedb.ssl_connection"));
      this.eastPanel.add(this.sslconnection, gridbagconstraints);
      this.sslconnection
         .addActionListener(
            new ActionListener() {
               @Override
               public void actionPerformed(ActionEvent evt) {
                  AbstractButton abstractButton = (AbstractButton)evt.getSource();
                  boolean selected = abstractButton.getModel().isSelected();
                  ChangeDBServerGUI.isMSSQLSSLConnection = selected;
                  if (selected) {
                     Font font = ChangeDBServerGUI.this.migrateLabel.getFont();
                     String alertMsg = MessageFormat.format(
                        ChangeDBServerGUI.rb.getString("ads.system.changedb.alert_ssl_migration_check"),
                        font.isBold() ? "bold" : "normal",
                        font.getFamily(),
                        font.getSize()
                     );
                     JEditorPane ep = new JEditorPane("text/html", alertMsg);
                     ep.addHyperlinkListener(new HyperlinkListener() {
                        @Override
                        public void hyperlinkUpdate(HyperlinkEvent e) {
                           if (e.getEventType().equals(EventType.ACTIVATED)) {
                              CommonUtil.openURLInBrowser(ChangeDBServerGUI.rb.getString("ads.system.redirect_changedb_helplink"));
                           }
                        }
                     });
                     ep.setBackground(ChangeDBServerGUI.this.migrateLabel.getBackground());
                     ep.setEditable(false);
                     JOptionPane.showMessageDialog(null, ep, ChangeDBServerGUI.this.alertTitle, 2);
                     ChangeDBServerGUI.this.toFront();
                  }
               }
            }
         );
      gridbagconstraints.gridx = 0;
      gridbagconstraints.gridy = 5;
      gridbagconstraints.gridwidth = 2;
      this.migrate.setBorder(BorderFactory.createLineBorder(Color.blue));
      this.winauthtype.setBorder(BorderFactory.createLineBorder(Color.blue));
      this.migrate.setText(rb.getString("ads.system.changedb.migrate_existing_data"));
      this.eastPanel.add(this.migrate, gridbagconstraints);
      this.migrate.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            AbstractButton abstractButton = (AbstractButton)evt.getSource();
            boolean selected = abstractButton.getModel().isSelected();
            ChangeDBServerGUI.migrateData = selected;
            if (!selected) {
               String alertMsg = ChangeDBServerGUI.rb.getString("ads.system.changedb.migrate_alert");
               JOptionPane.showMessageDialog(null, alertMsg, ChangeDBServerGUI.this.alertTitle, 2);
               ChangeDBServerGUI.this.toFront();
            }
         }
      });
      if (ChangeDBServerConsoleGUI.isAllowToConfigureExistingDB()) {
         this.migrate.setVisible(false);
         migrateData = false;
      }

      this.saveButton.setText(rb.getString("ads.system.changedb.configure_database"));
      gridbagconstraints.gridx = 0;
      gridbagconstraints.gridy = 6;
      gridbagconstraints.gridwidth = 1;
      this.saveButton.setPreferredSize(new Dimension(this.saveButton.getPreferredSize().width, 26));
      this.saveButton.setMargin(new Insets(9, 1, 9, 1));
      this.saveButton.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            ChangeDBServerGUI.this.testButton.setEnabled(false);
            ChangeDBServerGUI.this.saveButton.setEnabled(false);
            ChangeDBServerGUI.this.cancelButton.setEnabled(false);
            ChangeDBServerGUI.this.setEnabled(false);
            new Thread(ChangeDBServerGUI.this.new DBOperation(false)).start();
         }
      });
      this.testButton.setText(rb.getString("ads.system.changedb.test_connection"));
      gridbagconstraints.gridx = 1;
      gridbagconstraints.gridy = 6;
      this.testButton.setPreferredSize(new Dimension(110, 26));
      this.testButton.setMargin(new Insets(5, 1, 5, 1));
      this.testButton.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            ChangeDBServerGUI.this.testButton.setEnabled(false);
            ChangeDBServerGUI.this.saveButton.setEnabled(false);
            ChangeDBServerGUI.this.cancelButton.setEnabled(false);
            ChangeDBServerGUI.this.setEnabled(false);
            new Thread(ChangeDBServerGUI.this.new DBOperation(true)).start();
         }
      });
      this.cancelButton.setText(rb.getString("ads.system.changedb.cancel"));
      gridbagconstraints.gridx = 2;
      gridbagconstraints.gridy = 6;
      this.cancelButton.setPreferredSize(new Dimension(68, 26));
      this.cancelButton.setMargin(new Insets(9, 1, 9, 1));
      this.cancelButton.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent evt) {
            try {
               Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("stopDB");
               method.invoke(ChangeDBServerGUI.standAlonePersObj);
            } catch (Exception var3) {
               var3.printStackTrace();
            }

            System.exit(0);
         }
      });
      this.jpanel.setLocation(40, 150 + inc + l1);
      this.centerPanel.setPreferredSize(new Dimension(50, 100));
      this.jpanel.add(this.westPanel, "West");

      try {
         if (!ChangeDBServer.isWinAuthType()) {
            this.eastPanel.setBorder(new EmptyBorder(0, 0, 0, 70));
         } else {
            this.eastPanel.setBorder(new EmptyBorder(0, 0, 0, 70));
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      this.eastPanel.setSize(new Dimension(248, (int)this.eastPanel.getPreferredSize().getHeight()));
      this.jpanel.add(this.eastPanel, "East");
      this.jpanel.setSize(new Dimension(389, this.jpanel.getPreferredSize().height));
      jlayeredpane.add(this.jpanel, 0);
      jlayeredpane.add(this.saveButton, 0);
      this.saveButton
         .setBounds(
            70, 170 + l1 + inc + this.jpanel.getPreferredSize().height, this.saveButton.getPreferredSize().width, this.saveButton.getPreferredSize().height
         );
      jlayeredpane.add(this.testButton, 0);
      this.testButton
         .setBounds(
            80 + this.saveButton.getPreferredSize().width,
            170 + l1 + inc + this.jpanel.getPreferredSize().height,
            this.testButton.getPreferredSize().width,
            this.testButton.getPreferredSize().height
         );
      jlayeredpane.add(this.cancelButton, 0);
      this.cancelButton
         .setBounds(
            90 + this.saveButton.getPreferredSize().width + this.testButton.getPreferredSize().width,
            170 + l1 + inc + this.jpanel.getPreferredSize().height,
            this.cancelButton.getPreferredSize().width,
            this.cancelButton.getPreferredSize().height
         );
      this.jPanel1.setBounds(0, 0, 463, (int)Math.round(this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height) + 40);
      this.add(this.jPanel1, "Center");
      this.setTitle(CommonUtil.getProductDisplayName() + " - " + rb.getString("ads.system.changedb.configuration"));
      String meImg = System.getProperty("SERVER_HOME") + File.separator + "images" + File.separator + "AD360spFavicon.jpg";
      Image im = Toolkit.getDefaultToolkit().getImage(meImg);
      this.setIconImage(im);
      this.setSize(new Dimension(480, (int)Math.round(this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height) + 120));
   }

   private void doSaveDBOperation() {
      try {
         boolean validation = true;
         String stype = this.serverType.getSelectedItem().toString();
         String sname = this.serverAddress.getText();
         String sport = this.port.getText();
         String db = "";
         String domain = this.domainName.getText();
         String uname = this.userName.getText();
         String pwd = this.password.getText();
         String err = null;
         String serverType = "";
         new JSONObject();
         JSONArray idList = new JSONArray();
         boolean jEditor = false;
         if ("MSSQL Server".equalsIgnoreCase(stype)) {
            serverType = "mssql";
         } else if ("Mysql Server".equalsIgnoreCase(stype)) {
            serverType = "mysql";
         } else {
            serverType = "postgres";
         }

         boolean isWinAuthType = this.isWindowsAuthentication(stype);
         String instanceName = "";
         if (serverType.equals("postgres")) {
            String status = ChangeDBServer.checkAndDownloadPgsqlFolder(isBundled);
            if (!"true".equals(status)) {
               err = status;
               validation = false;
               jEditor = true;
            } else {
               try {
                  if (DBUtil.isBuiltInDB() && isBundled) {
                     URI connectionURI = ChangeDBHandler.getDBUrlProperties("url");
                     if (Integer.toString(connectionURI.getPort()).equals(sport)) {
                        err = "ads.system.changedb.alert_same_port";
                        validation = false;
                     }
                  }
               } catch (Exception var37) {
                  err = var37.getMessage();
                  validation = false;
               }
            }
         } else if (!sname.trim().equals("") && Pattern.matches("^[a-zA-Z0-9._-]+$", sname)) {
            if (sport.trim().equals("") && !isWinAuthType && !serverType.equals("mssql")) {
               err = "ads.system.changedb.alert_invalid_port";
               validation = false;
            } else if (uname.trim().equals("") && !isWinAuthType) {
               err = "ads.system.changedb.alert_invalid_user_name";
               validation = false;
            } else if (!sport.trim().equals("")) {
               int port = 0;

               try {
                  port = Integer.valueOf(sport);
               } catch (Exception var36) {
                  err = "ads.system.changedb.alert_invalid_port";
                  validation = false;
               }

               if (port < 1 || port > 65535) {
                  err = "ads.system.changedb.alert_invalid_port";
                  validation = false;
               }

               if (port > 49152 && serverType.equals("mssql")) {
                  err = "ads.system.changedb.alert_sql_dynamic_port";
                  this.loadingScreen.setVisible(false);
                  int warning = JOptionPane.showConfirmDialog(null, rb.getString(err), ChangeDBMigrationAlert.getGUITitle(), 2, 2);
                  if (warning != 0) {
                     return;
                  }

                  this.loadingScreen.setVisible(true);
               }
            } else if (serverType.equals("mssql") && !Pattern.matches("^[a-zA-Z0-9._-]+$", domain)) {
               err = "ads.system.changedb.alert_invalid_domain_name";
               validation = false;
            } else {
               try {
                  if (!isWinAuthType && !serverType.equals("mssql")) {
                     Integer.parseInt(sport);
                  }
               } catch (Exception var35) {
                  err = "ads.system.changedb.alert_invalid_port";
                  validation = false;
               }
            }
         } else {
            err = "ads.system.changedb.alert_invalid_host";
            validation = false;
         }

         System.setProperty("isMSSQLSSLConnection", String.valueOf(isMSSQLSSLConnection));
         String superUserPass = null;
         if (isBundled && validation) {
            ChangeDBHandler.updateBundledDBSettings("port", sport);
            ChangeDBHandler.executeBundledDBScriptFile("StartBundledDB" + (isWindows ? ".bat" : ".sh"), false);
            String superUserPassword = this.superPassword.getText();
            if (!superUserPassword.isEmpty()) {
               ChangeDBHandler.updateBundledDBSettings("superuser_pass", superUserPassword);
            }

            JSONObject prop = ChangeDBHandler.getBundledDBProperties();
            superUserPass = prop.getString("superuser_pass");
            String running = ChangeDBServer.isDBServerRunning(
                  serverType, sname, sport, isWinAuthType, domain, "postgres", superUserPassword, instanceName, isBundled
               )
               .replaceAll("<br>", "\n\t");
            if (!"yes".equals(running)) {
               if (running.indexOf("Invalid username or password") != -1) {
                  this.superPassword.setEditable(true);
                  err = "ads.system.changedb.alert_invalid_super_user_password";
                  validation = false;
               } else {
                  err = running;
                  validation = false;
               }
            } else {
               String conUrl = ChangeDBServer.getConnectionURL("postgres", sname, sport, false, null, null);
               if (prop.getBoolean("changePassword") && ChangeDBServer.checkExistingUser(conUrl, "postgres", superUserPass)) {
                  ChangeDBServer.changePostgresPassword(conUrl, "postgres", superUserPass, uname);
                  pwd = ChangeDBHandler.getBundledDBProperties().getString("password");
                  this.password.setText(pwd);
               }

               try {
                  ChangeDBServer.createPostgresUser(conUrl, "postgres", superUserPass, uname, pwd);
                  ChangeDBServer.dropExistingDB(conUrl, uname, pwd);
               } catch (Exception var39) {
                  log.log(Level.SEVERE, var39.getMessage(), (Throwable)var39);
                  ChangeDBMigrationAlert.GUIMessagePrompt(
                     MessageFormat.format(rb.getString("ads.system.changedb.alert_db_precheck_failed"), rb.getString("ads.common.text.email")),
                     ChangeDBMigrationAlert.getGUITitle(),
                     true
                  );
                  ChangeDBHandler.executeBundledDBScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), true);
                  System.exit(0);
               }
            }
         }

         if (validation && showDropdown) {
            err = "";

            for (ChangeDBServerGUI.CheckComboStore store : this.stores) {
               if (store.state && showDropdown) {
                  JSONObject productDetails = ChangeDBHandler.getProductDetails(this.productsList, store.id);
                  JSONObject prodProp = ChangeDBHandler.getProductProperties(
                     productDetails.getLong("PRODUCT_ID"), productDetails.optString("DATABASE_NAME", null)
                  );
                  prodProp.put("API_URL", "/RestAPI/ChangeDBAPI");

                  try {
                     if (!CommonUtil.getProductName().equalsIgnoreCase(productDetails.optString("PRODUCT_NAME", null))
                        && !ChangeDBHandler.checkChangeDBAPI(prodProp)) {
                        validation = false;
                        this.loadingScreen.setVisible(false);
                        err = "ads.system.changedb.alert_connect_err";
                        JOptionPane.showMessageDialog(null, rb.getString(err), this.alertTitle, 0);
                        this.toFront();
                        return;
                     }
                  } catch (Exception var34) {
                     validation = false;
                     err = err + store.id + " : " + var34.getMessage() + "\n";
                  }
               }
            }
         }

         for (ChangeDBServerGUI.CheckComboStore storex : this.stores) {
            if (storex.state) {
               JSONObject productDetails = ChangeDBHandler.getProductDetails(this.productsList, storex.id);
               idList.put(productDetails.getLong("PRODUCT_ID"));
            }
         }

         if (validation && serverType.equalsIgnoreCase("mssql")) {
            new JSONObject();
            if (!CommonUtil.isParentProduct() && showDropdown) {
               Properties result = ChangeDBHandler.checkBCPFiles(idList);
               if (!(Boolean)result.get("STATUS")) {
                  if (((String)result.get("STATUS_MESSAGE")).toLowerCase().contains("bcp")) {
                     err = "ads.system.changedb.alert_bcp_files_missing";
                  } else {
                     err = "ads.system.changedb.alert_sql_native_client_not_installed";
                  }

                  validation = false;
               }
            } else {
               String result = ChangeDBHandler.checkBCPFiles();
               if (!result.equalsIgnoreCase("BCP OK")) {
                  err = result;
                  validation = false;
               }
            }
         }

         if (!validation) {
            if (jEditor) {
               this.loadingScreen.setVisible(false);
               this.jEditorGui(err);
            } else {
               this.loadingScreen.setVisible(false);
               JOptionPane.showMessageDialog(null, rb.getString(err), this.alertTitle, 0);
               this.toFront();
               if (err.indexOf("ads.system.changedb.alert_sql_native_client_not_installed") != -1) {
                  try {
                     Runtime.getRuntime().exec("rundll32 url.dll,FileProtocolHandler " + CommonUtil.getProductParamValue("MIGRATE_HELP_LINK"));
                  } catch (Exception var33) {
                     var33.printStackTrace();
                  }
               }
            }
         } else {
            if (serverType.equalsIgnoreCase("mssql")) {
               String instanceDetails = this.sqlinstance.getSelectedItem() != null ? this.sqlinstance.getSelectedItem().toString() : null;
               instanceName = ChangeDBHandler.getInstanceName(instanceDetails);
            }

            try {
               ExecutorService executor = Executors.newFixedThreadPool(10);
               String running = ChangeDBServer.isDBServerRunning(serverType, sname, sport, isWinAuthType, domain, uname, pwd, instanceName, isBundled)
                  .replaceAll("<br>", "\n\t");
               String sourceRunning = ChangeDBServer.isActiveDBServerRunning();
               if ("yes".equals(running) && (!migrateData || "yes".equals(sourceRunning))) {
                  boolean isError = false;
                  if (!ChangeDBHandler.versionCheck(serverType, sname, sport, isWinAuthType, uname, pwd)) {
                     this.loadingScreen.setVisible(false);
                     String[] option = new String[]{rb.getString("ads.common.text.know_more")};
                     int knowMore = JOptionPane.showOptionDialog(
                        null,
                        new JLabel(MessageFormat.format(rb.getString("ads.system.changedb.version_error"), stype), null, 0),
                        this.alertTitle,
                        -1,
                        -1,
                        null,
                        option,
                        option[0]
                     );
                     this.toFront();
                     if (knowMore == 0) {
                        CommonUtil.openURLInBrowser("MIGRATE_HELP_LINK");
                     }

                     isError = true;
                  }

                  if (!isError) {
                     Pattern p = Pattern.compile("\\W");
                     String splChMsg = "";

                     for (int j = this.stores.length - 1; j >= 0; j--) {
                        if (this.stores[j].state) {
                           int id = ChangeDBHandler.getProductIndex(this.productsList, this.stores[j].id);
                           db = this.database[id].getText();
                           Matcher m = p.matcher(db);
                           if (m.find()) {
                              splChMsg = splChMsg + this.stores[j].id + " : " + rb.getString("ads.system.changedb.alert_invalid_database_name") + "\n";
                              isError = true;
                           }
                        }
                     }

                     if (isError) {
                        this.loadingScreen.setVisible(false);
                        JOptionPane.showMessageDialog(null, splChMsg, this.alertTitle, -1);
                        this.toFront();
                     }
                  }

                  String dbNames = "";
                  String errorMsg = "";
                  boolean isConfig = false;
                  if (!isError) {
                     for (int jx = this.stores.length - 1; jx >= 0; jx--) {
                        if (this.stores[jx].state) {
                           int id = ChangeDBHandler.getProductIndex(this.productsList, this.stores[jx].id);
                           db = this.database[id].getText();
                           String alert = ChangeDBServer.isDBExists(serverType, sname, sport, db, isWinAuthType, domain, uname, pwd, instanceName);
                           if ("true".equalsIgnoreCase(alert) && !ChangeDBServerConsoleGUI.isAllowToConfigureExistingDB()) {
                              isError = true;
                              dbNames = dbNames + db + ",";
                           } else if (!"true".equalsIgnoreCase(alert) && ChangeDBServerConsoleGUI.isAllowToConfigureExistingDB()) {
                              isError = true;
                              isConfig = true;
                              dbNames = dbNames + db + ",";
                           }
                        }
                     }

                     if (isError) {
                        this.loadingScreen.setVisible(false);
                        dbNames = dbNames.substring(0, dbNames.length() - 1);
                        String i18nKey = "ads.system.changedb.alert_dbnames_already_exists";
                        if (isConfig) {
                           i18nKey = "ads.system.changedb.alert_dbname_not_exists";
                        }

                        errorMsg = MessageFormat.format(rb.getString(i18nKey), dbNames);
                        JOptionPane.showMessageDialog(null, errorMsg, this.alertTitle, -1);
                        this.toFront();
                        isError = true;
                     }
                  }

                  if (!isError) {
                     ArrayList aList = new ArrayList();

                     for (int jxx = this.stores.length - 1; jxx >= 0; jxx--) {
                        int id = ChangeDBHandler.getProductIndex(this.productsList, this.stores[jxx].id);
                        String dbName = this.database[id].getText();
                        if (aList.indexOf(dbName) != -1) {
                           isError = true;
                           errorMsg = "ads.system.changedb.alert_duplicate_dbnames_found";
                           this.loadingScreen.setVisible(false);
                           JOptionPane.showMessageDialog(null, rb.getString(errorMsg), this.alertTitle, -1);
                           this.toFront();
                           break;
                        }

                        aList.add(dbName);
                     }
                  }

                  if (!isError) {
                     String errorMessage = "";

                     for (int jxx = this.stores.length - 1; jxx >= 0; jxx--) {
                        if (this.stores[jxx].state) {
                           JSONObject productDetails = ChangeDBHandler.getProductDetails(this.productsList, this.stores[jxx].id);
                           int id = ChangeDBHandler.getProductIndex(this.productsList, this.stores[jxx].id);
                           db = this.database[id].getText();
                           String alert = ChangeDBServer.createDB(serverType, sname, sport, db, isWinAuthType, domain, uname, pwd, instanceName);
                           if (alert.toLowerCase().indexOf("database") != -1
                              && alert.indexOf("already exist") != -1
                              && !ChangeDBServerConsoleGUI.isAllowToConfigureExistingDB()) {
                              Object[] var10000 = new Object[]{"OK", "Cancel"};
                              isError = true;
                              errorMessage = errorMessage
                                 + this.stores[jxx].id
                                 + " : "
                                 + MessageFormat.format(rb.getString("ads.system.changedb.alert_dbname_already_exists"), db)
                                 + "\n";
                           } else if (alert.indexOf("Successfully Executed") == -1 && !ChangeDBServerConsoleGUI.isAllowToConfigureExistingDB()) {
                              if (alert.toLowerCase().indexOf("syntax") == -1 && alert.indexOf("\"\"") == -1) {
                                 isError = true;
                                 errorMessage = errorMessage + this.stores[jxx].id + " : " + alert + "\n";
                              } else {
                                 isError = true;
                                 errorMessage = errorMessage + this.stores[jxx].id + " : " + rb.getString("ads.system.changedb.alert_invalid_dbname") + "\n";
                              }
                           } else {
                              if ("mssql".equalsIgnoreCase(serverType) && !ChangeDBHandler.isNamedInstance(sname, isWinAuthType, instanceName, uname, pwd)) {
                                 instanceName = "";
                              }

                              JSONObject params = new JSONObject();
                              params.put("SERVER", serverType);
                              params.put("SERVER_NAME", sname);
                              params.put("SERVER_PORT", sport);
                              params.put("DB", db);
                              params.put("IS_WIN_AUTH", isWinAuthType);
                              params.put("DOMAIN", domain);
                              params.put("UNAME", uname);
                              params.put("PASSWORD", pwd);
                              params.put("INSTANCE_NAME", instanceName);
                              params.put("BUILT_IN_DB", (String)this.dbDetMap.get("DB_SERVER_NAME"));
                              params.put("MIGRATE", migrateData);
                              params.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
                              params.put("IS_BUNDLED", isBundled);
                              if (!isBundled || !ChangeDBMigrationAlert.isSuperPassRequired() && migrateData && !CommonUtil.isFIPSModeEnabled()) {
                                 params.put("IS_SUPERPASS_REQUIRED", false);
                              } else {
                                 params.put("IS_SUPERPASS_REQUIRED", true);
                                 params.put("SUPERUSER_PASS", superUserPass);
                              }

                              ChangeDBMigrationAlert.setMigrationProperties("Migration", "Started");
                              if (showDropdown && !CommonUtil.getProductName().equalsIgnoreCase(productDetails.optString("PRODUCT_NAME", null))) {
                                 JSONObject var46 = ChangeDBHandler.getProductProperties(
                                    productDetails.getLong("PRODUCT_ID"), productDetails.optString("DATABASE_NAME", null)
                                 );
                                 var46.put("API_URL", "/RestAPI/ChangeDBAPI");
                                 Runnable worker = new ChangeDBServerGUI.MyRunnable(var46, params);
                                 executor.execute(worker);
                              } else {
                                 if (!StartupUtil.isFirstTimeStartup()) {
                                    if (!CommonUtil.getProductParamBooleanValue(CommonUtil.getProductId(), "SKIP_MIGRATION_BACKUP")) {
                                       ChangeDBHandler.backupDB();
                                       ChangeDBHandler.backupFiles();
                                    }

                                    if (!migrateData) {
                                       SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
                                       if (sslImpl.isSSLEnabled() && sslImpl.isKeystoreEncryptionEnabled()) {
                                          sslImpl.removeKeystoreMacro();
                                          sslImpl.setKeystoreEncryptionStatus(false);
                                          sslImpl.setKeystoreMacroRemoveStatus(true);
                                       }
                                    }
                                 } else {
                                    log.info("Product is not started so DB backup and file backup skipped.");
                                 }

                                 try {
                                    Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("stopDB");
                                    method.invoke(standAlonePersObj);
                                 } catch (Exception var32) {
                                    var32.printStackTrace();
                                 }

                                 ChangeDBHandler.changeDataBase(params);
                              }

                              errorMessage = errorMessage + this.stores[jxx].id + " : " + rb.getString("ads.system.changedb.success") + "\n";
                           }
                        }
                     }

                     executor.shutdown();

                     while (!executor.isTerminated()) {
                        log.info("waiting.....");
                        Thread.sleep(2000L);
                     }

                     String successMsg = "";
                     if (!isError) {
                        successMsg = stype + " " + rb.getString("ads.system.changedb.configured_success") + "\n";
                        if (!migrateData) {
                           if (HandShakeUtil.isServerListening()) {
                              successMsg = successMsg + rb.getString("ads.system.changedb.status_restart_product");
                           } else {
                              successMsg = successMsg + rb.getString("ads.system.changedb.status_start_product");
                           }

                           File file = new File(System.getProperty("server.conf") + File.separator + "changeDB.lock");
                           if (!file.exists()) {
                              file.createNewFile();
                           }
                        } else {
                           if (HandShakeUtil.isServerListening()) {
                              successMsg = successMsg + rb.getString("ads.system.changedb.status_migration_initiated");
                           } else {
                              successMsg = successMsg + rb.getString("ads.system.changedb.status_migration_initiated_start_product");
                           }

                           this.loading();
                        }
                     }

                     if (!successMsg.equals("")) {
                        if (!CommonUtil.isParentProduct() && !showDropdown) {
                           errorMessage = successMsg;
                        } else {
                           errorMessage = errorMessage + successMsg;
                        }

                        this.loadingScreen.setVisible(false);
                        JOptionPane.showMessageDialog(null, errorMessage, this.alertTitle, -1);
                        if (migrateData) {
                           showLoadingGUI(sport);
                        }

                        System.exit(0);
                     }

                     this.loadingScreen.setVisible(false);
                     JOptionPane.showMessageDialog(null, errorMessage, this.alertTitle, -1);
                     this.toFront();
                  }
               } else {
                  this.loadingScreen.setVisible(false);
                  JOptionPane.showMessageDialog(
                     null, "yes".equals(running) ? rb.getString(sourceRunning) : MessageFormat.format(running, sname), this.alertTitle, -1
                  );
                  this.toFront();
               }
            } catch (Exception var38) {
               if (ChangeDBMigrationAlert.getMigrationProperties("Migration").equalsIgnoreCase("Started")) {
                  ChangeDBMigrationAlert.setMigrationProperties("Migration", "Failed");
               }

               var38.printStackTrace();
               log.info(var38.getMessage());
               ChangeDBHandler.stopDBMigration("DBMigrationLoadingGUIPID");
            }
         }
      } catch (Exception var40) {
         var40.printStackTrace();
      }
   }

   private void doCheckDBOperation() {
      String stype = this.serverType.getSelectedItem().toString();
      String sname = this.serverAddress.getText();
      String sport = this.port.getText();
      String db = this.database[0].getText();
      String domain = this.domainName.getText();
      String uname = this.userName.getText();
      String pwd = this.password.getText();
      String serverType = "";
      System.setProperty("isMSSQLSSLConnection", String.valueOf(isMSSQLSSLConnection));
      if ("MSSQL Server".equals(stype)) {
         serverType = "mssql";
      } else if ("MySQL Server".equals(stype)) {
         serverType = "mysql";
      } else {
         serverType = "postgres";
      }

      boolean isWinAuthType = this.isWindowsAuthentication(stype);
      boolean validation = true;
      String err = null;
      String instanceName = null;
      boolean jEditor = false;
      if (serverType.equals("postgres")) {
         String status = ChangeDBServer.checkAndDownloadPgsqlFolder(isBundled);
         if (!"true".equals(status)) {
            err = status;
            validation = false;
            jEditor = true;
         } else {
            try {
               if (DBUtil.isBuiltInDB() && isBundled) {
                  URI connectionURI = ChangeDBHandler.getDBUrlProperties("url");
                  if (Integer.toString(connectionURI.getPort()).equals(sport)) {
                     err = "ads.system.changedb.alert_same_port";
                     validation = false;
                  }
               }
            } catch (Exception var29) {
               err = var29.getMessage();
               validation = false;
            }
         }
      } else if ((!sname.trim().equals("") || isWinAuthType) && Pattern.matches("^[a-zA-Z0-9._-]+$", sname)) {
         if (sport.trim().equals("") && !isWinAuthType && !serverType.equals("mssql")) {
            err = "ads.system.changedb.alert_invalid_port";
            validation = false;
         } else if (db.trim().equals("")) {
            err = "ads.system.changedb.alert_invalid_database_name";
            validation = false;
         } else if (uname.trim().equals("") && !isWinAuthType) {
            err = "ads.system.changedb.alert_invalid_user_name";
            validation = false;
         } else if (!sport.trim().equals("")) {
            int port = 0;

            try {
               port = Integer.valueOf(sport);
            } catch (Exception var28) {
               err = "ads.system.changedb.alert_invalid_port";
               validation = false;
            }

            if (port < 1 || port > 65535) {
               err = "ads.system.changedb.alert_invalid_port";
               validation = false;
            }

            if (port > 49152 && serverType.equals("mssql")) {
               err = "ads.system.changedb.alert_sql_dynamic_port";
               this.loadingScreen.setVisible(false);
               int warning = JOptionPane.showConfirmDialog(null, rb.getString(err), ChangeDBMigrationAlert.getGUITitle(), 2, 2);
               if (warning != 0) {
                  return;
               }

               this.loadingScreen.setVisible(true);
            }
         } else if (serverType.equals("mssql") && !Pattern.matches("^[a-zA-Z0-9._-]+$", domain)) {
            err = "ads.system.changedb.alert_invalid_domain_name";
            validation = false;
         } else {
            try {
               if (!isWinAuthType && !serverType.equals("mssql")) {
                  Integer.parseInt(sport);
               }
            } catch (Exception var27) {
               err = "ads.system.changedb.alert_invalid_port";
               validation = false;
            }
         }
      } else {
         err = "ads.system.changedb.alert_invalid_host";
         validation = false;
      }

      try {
         if (isBundled && validation) {
            ChangeDBHandler.updateBundledDBSettings("port", sport);
            String superUserPassword = this.superPassword.getText();
            if (!superUserPassword.isEmpty()) {
               ChangeDBHandler.updateBundledDBSettings("superuser_pass", superUserPassword);
            }

            ChangeDBHandler.executeBundledDBScriptFile("StartBundledDB" + (isWindows ? ".bat" : ".sh"), false);
            JSONObject prop = ChangeDBHandler.getBundledDBProperties();
            if (prop == null) {
               ChangeDBMigrationAlert.GUIMessagePrompt(rb.getString("ads.system.changedb.alert_db_exception"), ChangeDBMigrationAlert.getGUITitle(), true);
               System.exit(0);
            }

            String conUrl = ChangeDBServer.getConnectionURL("postgres", sname, sport, false, null, null);
            String running = ChangeDBServer.isDBServerRunning(
                  serverType, sname, sport, isWinAuthType, domain, "postgres", prop.getString("superuser_pass"), instanceName, isBundled
               )
               .replaceAll("<br>", "\n\t");
            if (!"yes".equals(running)) {
               if (running.indexOf("Invalid username or password") != -1) {
                  this.superPassword.setEditable(true);
                  err = "ads.system.changedb.alert_invalid_super_user_password";
                  validation = false;
               } else {
                  err = running;
                  validation = false;
               }
            } else {
               ChangeDBServer.createPostgresUser(conUrl, "postgres", prop.getString("superuser_pass"), uname, pwd);
               if (prop.getBoolean("changePassword") && ChangeDBServer.checkExistingUser(conUrl, "postgres", prop.getString("superuser_pass"))) {
                  ChangeDBServer.changePostgresPassword(conUrl, "postgres", prop.getString("superuser_pass"), prop.getString("username"));
                  pwd = ChangeDBHandler.getBundledDBProperties().getString("password");
                  this.password.setText(pwd);
               }
            }
         }
      } catch (Exception var26) {
         log.log(Level.SEVERE, var26.getMessage(), (Throwable)var26);
      }

      if (validation && showDropdown) {
         StringBuilder apiUrl = null;
         JSONObject prodProp = new JSONObject();
         err = "";

         for (ChangeDBServerGUI.CheckComboStore store : this.stores) {
            if (store.state) {
               try {
                  JSONObject productDetails = ChangeDBHandler.getProductDetails(this.productsList, store.id);
                  prodProp = ChangeDBHandler.getProductProperties(productDetails.getLong("PRODUCT_ID"), productDetails.optString("DATABASE_NAME", null));
                  prodProp.put("API_URL", "/RestAPI/ChangeDBAPI");
                  if (!CommonUtil.getProductName().equalsIgnoreCase(productDetails.optString("PRODUCT_NAME", null))
                     && !ChangeDBHandler.checkChangeDBAPI(prodProp)) {
                     validation = false;
                     err = MessageFormat.format(rb.getString("ads.system.changedb.alert_cound_not_connect"), store.id);
                  }
               } catch (Exception var25) {
                  validation = false;
                  err = err + store.id + " : " + var25.getMessage() + "\n";
                  log.info("error message : " + err);
                  log.info("prod prop : " + prodProp);
               }
            }
         }
      }

      if (!validation && err != null) {
         if (jEditor) {
            this.loadingScreen.setVisible(false);
            this.jEditorGui(err);
         } else {
            this.loadingScreen.setVisible(false);
            JOptionPane.showMessageDialog(null, rb.getString(err), this.alertTitle, 0);
            this.toFront();
         }
      } else if (validation) {
         if (serverType.equalsIgnoreCase("mssql")) {
            String instanceDetails = this.sqlinstance.getSelectedItem() != null ? this.sqlinstance.getSelectedItem().toString() : null;
            instanceName = ChangeDBHandler.getInstanceName(instanceDetails);
         }

         String running = "no";

         try {
            running = ChangeDBServer.isDBServerRunning(serverType, sname, sport, isWinAuthType, domain, uname, pwd, instanceName, isBundled)
               .replaceAll("<br>", "\n\t");
            if ("yes".equals(running)) {
               if ("MSSQL Server".equals(stype)) {
                  JSONObject sqlValidation = ChangeDBHandler.sqlServerValidation(sname, uname, pwd, isWinAuthType, instanceName);
                  if (sqlValidation.has("eSTATUS")) {
                     this.loadingScreen.setVisible(false);
                     String errorMsg = rb.getString(sqlValidation.get("eSTATUS").toString());
                     JOptionPane.showMessageDialog(null, errorMsg, this.alertTitle, 2);
                     this.toFront();
                     Runtime.getRuntime().exec("rundll32 url.dll,FileProtocolHandler " + CommonUtil.getProductParamValue("MIGRATE_HELP_LINK"));
                     throw new Exception(errorMsg);
                  }
               }

               this.loadingScreen.setVisible(false);
               if (!ChangeDBHandler.versionCheck(serverType, sname, sport, isWinAuthType, uname, pwd)) {
                  String[] option = new String[]{rb.getString("ads.common.text.know_more")};
                  int knowMore = JOptionPane.showOptionDialog(
                     null,
                     new JLabel(MessageFormat.format(rb.getString("ads.system.changedb.version_error"), stype), null, 0),
                     this.alertTitle,
                     -1,
                     -1,
                     null,
                     option,
                     option[0]
                  );
                  this.toFront();
                  if (knowMore == 0) {
                     try {
                        Runtime.getRuntime().exec("rundll32 url.dll,FileProtocolHandler " + CommonUtil.getProductParamValue("MIGRATE_HELP_LINK"));
                     } catch (Exception var23) {
                        var23.printStackTrace();
                     }
                  }
               } else {
                  JOptionPane.showMessageDialog(null, new JLabel(rb.getString("ads.system.changedb.connection_established_success"), 0), this.alertTitle, -1);
                  this.toFront();
               }
            } else {
               this.loadingScreen.setVisible(false);
               JOptionPane.showMessageDialog(null, MessageFormat.format(running, sname), this.alertTitle, -1);
               this.toFront();
            }
         } catch (Exception var24) {
            log.log(Level.SEVERE, var24.getMessage(), (Throwable)var24);
            JOptionPane.showMessageDialog(null, new JLabel(rb.getString("ads.system.changedb.connection_established_failed"), 0), this.alertTitle, 0);
         }
      }

      if (isBundled) {
         ChangeDBHandler.executeBundledDBScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), false);
      }
   }

   private Object[] getNamedInstance(String hostName) {
      try {
         JSONObject sqlInstances = ChangeDBHandler.getServerInstances(hostName);
         if (!sqlInstances.has("eSTATUS")) {
            Vector v = (Vector)sqlInstances.get("vectorObject");
            return v.toArray();
         }

         JOptionPane.showMessageDialog(null, sqlInstances.get("eSTATUS"), this.alertTitle, -1);
         this.toFront();
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return new Object[1];
   }

   private boolean isWindowsAuthentication(String stype) {
      boolean isWinAuthType = false;
      if ("MSSQL Server".equals(stype)) {
         Object[] authType = this.winauthtype.getSelectedObjects();
         if (authType != null) {
            isWinAuthType = true;
         }
      }

      return isWinAuthType;
   }

   public static void main(String[] args) throws Exception {
      CommonUtil.intializeCacheRepository();
      System.setProperty("server.conf", System.getProperty("server.home") + "/conf");
      LoggerUtil.initLog("changedbserver");
      HAHandler.setProductHome(System.getProperty("server.home"));
      rb = I18N.getSystemInstance().getSystemBundle();
      String alertTitle = rb.getString("ads.system.changedb.display_name") + " - " + rb.getString("ads.system.changedb.changedb_error");
      if (HAHandler.isHAEnabled()) {
         JOptionPane.showMessageDialog(null, rb.getString("ads.system.changedb.alert_ha_enabled"), alertTitle, 0);
         System.exit(0);
      }

      if ("true".equals(StartupUtil.getProductDetails("IS_CLUSTER_ENABLED", null))) {
         JOptionPane.showMessageDialog(null, rb.getString("ads.system.changedb.alert_lb_setup__enabled"), alertTitle, 0);
         System.exit(0);
      }

      if (ChangeDBMigrationAlert.isActiveMigrationRunning()) {
         ChangeDBMigrationAlert.GUIMessagePrompt(rb.getString("ads.system.changedb.alert_migration_inprogress"), alertTitle, true);
         System.exit(0);
      }

      try {
         Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("startServer");
         method.invoke(standAlonePersObj);
      } catch (Exception var4) {
         var4.printStackTrace();
         if (!var4.getCause().toString().contains("ServerStatus")) {
            ChangeDBMigrationAlert.GUIMessagePrompt(
               MessageFormat.format(rb.getString("ads.system.changedb.alert_bat_file_exception"), rb.getString("ads.common.text.email")), alertTitle, true
            );
            System.exit(0);
         }
      }

      if ("true".equalsIgnoreCase(CommonUtil.getProductParamValue("RESTRICT_ONLINE_CHANGEDB")) && HandShakeUtil.isServerListening()) {
         JOptionPane.showMessageDialog(
            null, MessageFormat.format(rb.getString("ads.system.changedb.alert_server_running"), CommonUtil.getProductDisplayName()), alertTitle, -1
         );
         System.exit(0);
      }

      File lock = new File(".lock");
      if (!lock.exists() || !CommonUtil.isParentProduct()) {
         showDropdown = false;
      }

      ChangeDBServerGUI obj = new ChangeDBServerGUI();
      obj.setLayout(new BorderLayout());
      obj.setLocation(300, 100);
      obj.setVisible(true);
      obj.addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent e) {
            try {
               Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("stopDB");
               method.invoke(ChangeDBServerGUI.standAlonePersObj);
            } catch (Exception var3) {
               var3.printStackTrace();
            }
         }
      });
   }

   public void callMYSQLUI() throws Exception {
      this.sqlinstance.setVisible(false);
      this.sqlinstancelabel.setVisible(false);
      this.authtypelabel.setVisible(false);
      this.radioPanel.setVisible(false);
      this.domainlabel.setVisible(false);
      this.domainName.setVisible(false);
      this.database[0].setLocation((int)this.database[0].getLocation().getX(), (int)this.database[0].getLocation().getY() - 60);
      this.dblabel[0].setLocation((int)this.dblabel[0].getLocation().getX(), (int)this.dblabel[0].getLocation().getY() - 60);
      this.userLabel.setLocation((int)this.userLabel.getLocation().getX(), (int)this.userLabel.getLocation().getY() - 60);
      this.userName.setLocation((int)this.userName.getLocation().getX(), (int)this.userName.getLocation().getY() - 60);
      this.pwdlabel.setLocation((int)this.pwdlabel.getLocation().getX(), (int)this.pwdlabel.getLocation().getY() - 60);
      this.password.setLocation((int)this.password.getLocation().getX(), (int)this.password.getLocation().getY() - 60);
      this.saveButton.setLocation((int)this.saveButton.getLocation().getX(), (int)this.saveButton.getLocation().getY() - 60);
      this.cancelButton.setLocation((int)this.cancelButton.getLocation().getX(), (int)this.cancelButton.getLocation().getY() - 60);
      this.testButton.setLocation((int)this.testButton.getLocation().getX(), (int)this.testButton.getLocation().getY() - 60);
      this.serverType.setSelectedItem("Mysql Server");
      this.dblabel[0].setBounds(40, 160, 110, 15);
      this.database[0].setBounds(180, 180, 180, 19);
      this.userLabel.setBounds(40, 210, 110, 15);
      this.userName.setBounds(180, 210, 180, 19);
      this.pwdlabel.setBounds(40, 240, 110, 15);
      this.password.setBounds(180, 240, 180, 19);
      this.cancelButton.setBounds(190, 270, 80, 25);
      this.testButton.setBounds(280, 270, 80, 25);
      this.saveButton.setBounds(100, 270, 80, 25);
      this.serverAddress.setText("");
      this.port.setText("");
      this.superPwdlabel.setVisible(false);
      this.superPassword.setVisible(false);
      this.userLabel.setVisible(true);
      this.pwdlabel.setVisible(true);
      this.userName.setVisible(true);
      this.password.setVisible(true);
      this.pwdEmptyLabel.setVisible(true);
      this.dblabel[0].setVisible(true);
      this.userName.setText("");
      this.password.setText("");
      String stype = ChangeDBServer.getActiveDB();
      if (stype.equals("mssql")) {
         this.userName.setText((String)this.dbDetMap.get("USENAME"));
         this.password.setText("");
      }
   }

   public void callPGSQLUI() throws Exception {
      this.sqlinstance.setVisible(false);
      this.sqlinstancelabel.setVisible(false);
      this.authtypelabel.setVisible(false);
      this.radioPanel.setVisible(false);
      this.domainlabel.setVisible(false);
      this.domainName.setVisible(false);
      this.openButton.setVisible(false);
      this.openButton1.setVisible(false);
      this.sslconnection.setVisible(false);
      this.superPwdlabel.setVisible(false);
      this.superPassword.setVisible(false);
      this.dblabel[0].setLocation((int)this.dblabel[0].getLocation().getX(), (int)this.port.getLocation().getY() + 30);
      this.panel1.setLocation((int)this.panel1.getLocation().getX(), (int)this.port.getLocation().getY() + 25);
      this.jpanel.setLocation((int)this.jpanel.getLocation().getX(), (int)this.panel1.getLocation().getY() + this.panel1.getPreferredSize().height + 10);
      this.serverType.setSelectedItem("PostgreSQL Server");
      String host = "";
      String portNo = "";
      String username = "";
      if ("postgres".equalsIgnoreCase(ChangeDBServer.getActiveDB())) {
         host = (String)this.dbDetMap.get("HOST");
         portNo = (String)this.dbDetMap.get("PORT");
         username = (String)this.dbDetMap.get("USERNAME");
      }

      this.serverAddress.setText(host);
      this.serverAddress.setEditable(true);
      this.port.setText(portNo);
      this.port.setEditable(true);
      this.userLabel.setVisible(true);
      this.pwdlabel.setVisible(true);
      this.userName.setVisible(true);
      this.userName.setEditable(true);
      this.dblabel[0].setVisible(true);
      this.database[0].setVisible(true);
      this.database[0].setEditable(true);
      isBundled = false;
      if (this.eastPanel != null) {
         this.eastPanel.setBorder(new EmptyBorder(0, 0, 0, 70));
      }

      this.password.setVisible(true);
      this.password.setEditable(true);
      this.pwdEmptyLabel.setVisible(true);
      this.userName.setText(username);
      this.password.setText("");
      String stype = ChangeDBServer.getActiveDB();
      Dimension dimension = this.jpanel.getPreferredSize();
      int l1 = dimension.height;
      this.jpanel.setSize(new Dimension(389, l1));
      this.saveButton.setLocation(70, (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20);
      this.testButton
         .setLocation(80 + this.saveButton.getPreferredSize().width, (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20);
      this.cancelButton
         .setLocation(
            90 + this.saveButton.getPreferredSize().width + this.testButton.getPreferredSize().width,
            (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20
         );
      this.jPanel1.setSize(new Dimension(463, (int)Math.round(this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height) + 40));
      this.setSize(new Dimension(480, (int)Math.round(this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height) + 120));
   }

   public void callMSSQLUI() throws Exception {
      HashMap hash = null;
      this.sqlinstance.setVisible(true);
      this.sqlinstancelabel.setVisible(true);
      this.authtypelabel.setVisible(true);
      this.radioPanel.setVisible(true);
      this.openButton.setVisible(false);
      this.openButton1.setVisible(false);
      this.dblabel[0].setVisible(true);
      this.dblabel[0].setVisible(true);
      this.database[0].setVisible(true);
      this.database[0].setEditable(true);
      this.sslconnection.setVisible(true);
      this.userName.setEditable(true);
      this.password.setEditable(true);
      this.serverAddress.setEditable(true);
      this.port.setEditable(true);
      this.superPwdlabel.setVisible(false);
      this.superPassword.setVisible(false);
      isBundled = false;
      this.dblabel[0].setLocation((int)this.dblabel[0].getLocation().getX(), (int)this.dblabel[0].getLocation().getY() + 50);
      this.panel1.setLocation((int)this.panel1.getLocation().getX(), (int)this.panel1.getLocation().getY() + 50);
      this.jpanel.setLocation((int)this.jpanel.getLocation().getX(), (int)this.panel1.getLocation().getY() + this.panel1.getPreferredSize().height);
      hash = ChangeDBServer.getDBDetails("mssql");
      if (!ChangeDBServer.isWinAuthType()) {
         this.winauthtype.setSelected(false);
         this.sqlauthtype.setSelected(true);
         this.domainlabel.setVisible(false);
         this.domainName.setVisible(false);
         this.userLabel.setVisible(true);
         this.userName.setVisible(true);
         if (this.eastPanel != null) {
            this.eastPanel.setBorder(new EmptyBorder(0, 0, 0, 70));
         }

         this.pwdlabel.setVisible(true);
         this.password.setVisible(true);
         this.pwdEmptyLabel.setVisible(true);
         Dimension dimension = this.jpanel.getPreferredSize();
         int l1 = dimension.height;
         this.jpanel.setSize(new Dimension(389, l1));
         String stype = ChangeDBServer.getActiveDB();
         this.userName.setText("");
         if (stype.equals("mysql") || stype.equals("postgres")) {
            this.userName.setText("");
            this.password.setText("");
         }
      } else {
         boolean isWinAuth = false;
         if (hash.get("DOMAINNAME") != null && hash.get("USERNAME") != null) {
            isWinAuth = true;
         }

         this.sqlauthtype.setSelected(false);
         this.winauthtype.setSelected(true);
         this.domainlabel.setVisible(isWinAuth);
         this.domainName.setVisible(isWinAuth);
         this.domainName.setText((String)hash.get("DOMAINNAME"));
         this.userLabel.setVisible(isWinAuth);
         this.userName.setVisible(isWinAuth);
         if (this.eastPanel != null) {
            this.eastPanel.setBorder(new EmptyBorder(0, 0, 0, 65));
         }

         this.pwdlabel.setVisible(isWinAuth);
         this.password.setVisible(isWinAuth);
         this.pwdEmptyLabel.setVisible(isWinAuth);
         Dimension dimension = this.jpanel.getPreferredSize();
         int l1 = dimension.height;
         this.jpanel.setSize(new Dimension(385, l1));
      }

      this.saveButton.setLocation(70, (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20);
      this.testButton
         .setLocation(80 + this.saveButton.getPreferredSize().width, (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20);
      this.cancelButton
         .setLocation(
            90 + this.saveButton.getPreferredSize().width + this.testButton.getPreferredSize().width,
            (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20
         );
      String host = "";
      String portNo = "";
      String username = "";
      ArrayList<String> serverInstance = null;
      if ("mssql".equalsIgnoreCase(ChangeDBServer.getActiveDB())) {
         host = (String)this.dbDetMap.get("HOST");
         portNo = (String)this.dbDetMap.get("PORT");
         username = (String)this.dbDetMap.get("USERNAME");
         serverInstance = (ArrayList<String>)this.dbDetMap.get("SERVERINSTANCE");
      }

      this.serverAddress.setText(host);
      this.port.setText(portNo);
      if (serverInstance != null) {
         this.sqlinstance.setModel(new DefaultComboBoxModel<>(serverInstance.toArray()));
      }

      this.password.setText("");
      this.userName.setText(username);
      this.jPanel1.setSize(new Dimension(463, (int)Math.round(this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height) + 40));
      this.setSize(new Dimension(480, (int)Math.round(this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height) + 120));
   }

   public void callBUNDLEDPGSQLUI() throws Exception {
      this.sqlinstance.setVisible(false);
      this.sqlinstancelabel.setVisible(false);
      this.authtypelabel.setVisible(false);
      this.radioPanel.setVisible(false);
      this.domainlabel.setVisible(false);
      this.domainName.setVisible(false);
      this.openButton.setVisible(false);
      this.openButton1.setVisible(false);
      this.sslconnection.setVisible(false);
      this.dblabel[0].setLocation((int)this.dblabel[0].getLocation().getX(), (int)this.port.getLocation().getY() + 25);
      this.dblabel[0].setVisible(false);
      this.panel1.setLocation((int)this.panel1.getLocation().getX(), (int)this.port.getLocation().getY() + 25);
      this.jpanel.setLocation((int)this.jpanel.getLocation().getX(), (int)this.panel1.getLocation().getY() + this.panel1.getPreferredSize().height + 10);
      JSONObject prop = ChangeDBHandler.getBundledDBProperties();
      if (prop == null) {
         ChangeDBMigrationAlert.GUIMessagePrompt(rb.getString("ads.system.changedb.alert_db_exception"), ChangeDBMigrationAlert.getGUITitle(), true);
         System.exit(0);
      }

      String host = prop.get("host").toString();
      String portNo = prop.get("port").toString();
      String username = prop.get("username").toString();
      String pass = prop.get("password").toString();
      String dbName = prop.get("dbname").toString();
      String superUserPass = prop.get("superuser_pass").toString();
      this.serverType.setSelectedItem("bundled PostgreSQL Server");
      this.serverAddress.setText(host);
      this.serverAddress.setEditable(false);
      this.port.setText(portNo);
      this.port.setEditable("mysql".equals(ChangeDBServer.getActiveDB()));
      this.userLabel.setVisible(false);
      this.pwdlabel.setVisible(false);
      this.superPwdlabel.setVisible(true);
      this.userName.setVisible(false);
      if (this.eastPanel != null) {
         this.eastPanel.setBorder(new EmptyBorder(0, 0, 0, 110));
      }

      this.password.setVisible(false);
      this.pwdEmptyLabel.setVisible(false);
      this.userName.setText(username);
      this.userName.setEditable(false);
      this.password.setText(pass);
      this.superPassword.setVisible(true);
      this.superPassword.setText(superUserPass);
      this.password.setEditable(false);
      this.database[0].setVisible(false);
      this.database[0].setEditable(false);
      this.database[0].setText(dbName);
      isBundled = true;
      Dimension dimension = this.jpanel.getPreferredSize();
      int l1 = dimension.height;
      this.jpanel.setSize(new Dimension(389, l1));
      this.saveButton.setLocation(70, (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20);
      this.testButton
         .setLocation(80 + this.saveButton.getPreferredSize().width, (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20);
      this.cancelButton
         .setLocation(
            90 + this.saveButton.getPreferredSize().width + this.testButton.getPreferredSize().width,
            (int)this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height + 20
         );
      this.jPanel1.setSize(new Dimension(463, (int)Math.round(this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height) + 40));
      this.setSize(new Dimension(480, (int)Math.round(this.jpanel.getLocation().getY() + this.jpanel.getPreferredSize().height) + 120));
   }

   private void loading() {
      try {
         JLabel textLabel = new JLabel(rb.getString("ads.system.changedb.process_loading"));
         String homeDir = System.getProperty("server.home");
         textLabel.setIcon(new ImageIcon(homeDir + File.separator + "images" + File.separator + "progressbar.gif"));
         textLabel.setHorizontalAlignment(0);
         textLabel.setHorizontalTextPosition(0);
         textLabel.setVerticalTextPosition(1);
         this.loadingScreen.getContentPane().add(textLabel);
         this.loadingScreen.setSize(250, 100);
         this.loadingScreen.setLocationRelativeTo(null);
         this.loadingScreen.setVisible(true);
      } catch (Exception var3) {
         log.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }
   }

   private void jEditorGui(String message) {
      if (!"true".equals(message)) {
         JEditorPane ep = new JEditorPane("text/html", message);
         ep.setBackground(this.migrateLabel.getBackground());
         ep.setEditable(false);
         JOptionPane.showMessageDialog(null, ep, this.alertTitle, 2);
      }
   }

   protected static void showLoadingGUI(String port) throws Exception {
      ProcessBuilder processBuilder = new ProcessBuilder();
      String[] cmd = new String[]{
         "java",
         "-Dserver.home=" + System.getProperty("server.home"),
         "-Djava.i18n.resource.system_baseName=" + System.getProperty("java.i18n.resource.system_baseName"),
         "-cp",
         ChangeDBHandler.getClassPath(),
         "com.manageengine.ads.fw.db.changedb.DBMigrationLoadingGUI",
         port
      };
      processBuilder.command(cmd);
      processBuilder.start();
   }

   static {
      try {
         standAlonePersObj = Class.forName("com.adventnet.persistence.StandAlonePersistence").newInstance();
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }

   class CheckComboRenderer implements ListCellRenderer {
      JCheckBox checkBox = new JCheckBox();

      public CheckComboRenderer() {
      }

      @Override
      public Component getListCellRendererComponent(JList list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
         ChangeDBServerGUI.CheckComboStore store = (ChangeDBServerGUI.CheckComboStore)value;
         this.checkBox.setText(store.id);
         this.checkBox.setSelected(store.state);
         this.checkBox.setBackground(isSelected ? UIManager.getColor("ComboBox.selectionBackground") : UIManager.getColor("Panel.background"));
         return this.checkBox;
      }
   }

   class CheckComboStore {
      String id;
      Boolean state;

      public CheckComboStore(String id, Boolean state) {
         this.id = id;
         this.state = state;
      }
   }

   public class DBOperation implements Runnable {
      boolean doCheck = true;

      public DBOperation(boolean flag) {
         this.doCheck = flag;
      }

      @Override
      public void run() {
         ChangeDBServerGUI.this.loading();
         if (this.doCheck) {
            ChangeDBServerGUI.this.doCheckDBOperation();
         } else {
            ChangeDBServerGUI.this.doSaveDBOperation();
         }

         ChangeDBServerGUI.this.loadingScreen.dispose();
         ChangeDBServerGUI.this.setEnabled(true);
         ChangeDBServerGUI.this.testButton.setEnabled(true);
         ChangeDBServerGUI.this.saveButton.setEnabled(true);
         ChangeDBServerGUI.this.cancelButton.setEnabled(true);
         ChangeDBServerGUI.this.toFront();
      }
   }

   public static class MyRunnable implements Runnable {
      private final JSONObject prodProp;
      private JSONObject params;

      MyRunnable(JSONObject prodProp, JSONObject params) {
         this.prodProp = prodProp;
         this.params = params;
      }

      @Override
      public void run() {
         StringBuilder apiUrl = null;

         try {
            RestAPI restAPI = new RestAPI();
            Properties param = new Properties();
            param.put("params", this.params);
            restAPI.execute((Long)this.prodProp.get("PRODUCT_ID"), "CHANGE_DB", param);
         } catch (Exception var4) {
            var4.printStackTrace();
         }
      }
   }
}
