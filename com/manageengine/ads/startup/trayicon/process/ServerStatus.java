package com.manageengine.ads.startup.trayicon.process;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.startup.process.InvokeClass;
import com.manageengine.ads.startup.trayicon.TrayIconHandler;
import com.manageengine.ads.startup.util.ServerHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.text.MessageFormat;
import java.util.Properties;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextField;

public class ServerStatus extends JDialog implements InvokeClass {
   private static String serverStatusTitle;
   private static String productDisplayName;
   private static String productLocation;
   public static String productRunning = null;
   private JButton jButton1;
   private JCheckBox jCheckBox1;
   private JLabel jLabel1;
   private JLabel jLabel2;
   private JLabel jLabel3;
   private JLabel jLabel4;
   private JLabel jLabel5;
   private JLabel jLabel6;
   private JPanel jPanel1;
   private JPanel jPanel2;
   private JSeparator jSeparator1;
   private JTextField jTextField1;
   private JTextField jTextField2;
   private JTextField jTextField3;
   private JLabel titleImageLabel;

   public ServerStatus() {
      this(new JFrame(), false);
   }

   public ServerStatus(Frame parent, boolean modal) {
      super(parent, modal);
      this.addWindowListener(new WindowListener() {
         @Override
         public void windowActivated(WindowEvent e) {
         }

         @Override
         public void windowClosed(WindowEvent e) {
            try {
               TrayIconHandler.setServerRunningStatus(true);
            } catch (Exception var3) {
               var3.printStackTrace();
            }
         }

         @Override
         public void windowClosing(WindowEvent e) {
         }

         @Override
         public void windowDeactivated(WindowEvent e) {
         }

         @Override
         public void windowDeiconified(WindowEvent e) {
         }

         @Override
         public void windowIconified(WindowEvent e) {
         }

         @Override
         public void windowOpened(WindowEvent e) {
         }
      });
   }

   @Override
   public void executeProgram(Properties additionalParams, String[] args) {
      String productTagName = additionalParams.getProperty("ProductName");

      try {
         TrayIconHandler.setServerRunningStatus(false);
         productLocation = TrayIconHandler.getInstallationLocation(productTagName);
         productLocation = productLocation == null ? System.getProperty("server.home") : productLocation;
         String confFileName = productLocation.trim() + File.separator + "conf" + File.separator + "product.conf";
         serverStatusTitle = StartupUtil.getProductDetails("product.display_name", confFileName);
         serverStatusTitle = serverStatusTitle == null ? StartupUtil.getProductDetails("product.name", confFileName) : serverStatusTitle;
         serverStatusTitle = serverStatusTitle + " " + StartupUtil.getProductDetails("product.version", confFileName);
         String prodDetailFile = productLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
         productDisplayName = StartupUtil.getProductDetails("DISPLAY_NAME", prodDetailFile);
         this.setTitle(serverStatusTitle);
         String urlStr = StartupUtil.getProductURL(productTagName);
         this.initComponents();
         ADSResourceBundle rb = null;

         try {
            if (System.getProperty("java.i18n.resource.system_baseName") != null) {
               rb = I18N.getSystemInstance().getSystemBundle();
            }
         } catch (Exception var14) {
            var14.printStackTrace();
         }

         if (ServerHandler.isServerRunning(urlStr)) {
            productRunning = rb != null && rb.containsKey("ads.system.trayicon.server_Running")
               ? rb.getString("ads.system.trayicon.server_Running")
               : "Running";
            this.jLabel4.setForeground(new Color(0, 150, 0));
         } else {
            productRunning = rb != null && rb.containsKey("ads.system.trayicon.server_not_running")
               ? rb.getString("ads.system.trayicon.server_not_running")
               : "Not Running";
            this.jLabel4.setForeground(new Color(255, 0, 0));
         }

         this.jLabel4.setText(productRunning);
         String serverAddr = urlStr.substring(urlStr.indexOf("//")).replace("//", "");
         this.jTextField3.setText(serverAddr);
         this.jCheckBox1
            .setToolTipText(
               rb != null && rb.containsKey("ads.system.trayicon.check_box")
                  ? MessageFormat.format(rb.getString("ads.system.trayicon.check_box"), productDisplayName)
                  : "Check the checkbox if you want to Start " + productDisplayName + " at windows startup"
            );
         this.jLabel6
            .setText(
               rb != null && rb.containsKey("ads.system.trayicon.start_automatic")
                  ? MessageFormat.format(rb.getString("ads.system.trayicon.start_automatic"), productDisplayName)
                  : "Start " + productDisplayName + " automatically at windows startup"
            );
         productLocation = productLocation.trim() + File.separator + "bin";
         if (new File(productLocation + File.separator + "status.vbs").exists()) {
            String command = "cscript status.vbs";
            Process p = null;
            String commandOutput = "";
            p = Runtime.getRuntime().exec(command, null, new File(productLocation));
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String str = null;

            while ((str = br.readLine()) != null) {
               commandOutput = str;
            }

            p.waitFor();
            if (commandOutput.equalsIgnoreCase("Auto")) {
               this.jCheckBox1.setSelected(true);
            } else {
               this.jCheckBox1.setSelected(false);
            }
         } else {
            this.jPanel1.remove(this.jCheckBox1);
            this.jPanel1.remove(this.jLabel6);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
         throw new RuntimeException("Exception occurred while trying to find server status", var15);
      }

      this.setVisible(true);
   }

   private String getServerIP() {
      try {
         InetAddress localHost = InetAddress.getLocalHost();
         return localHost.getHostAddress();
      } catch (UnknownHostException var2) {
         var2.printStackTrace();
         return null;
      }
   }

   private String getServerName() {
      try {
         InetAddress localHost = InetAddress.getLocalHost();
         return localHost.getHostName();
      } catch (UnknownHostException var2) {
         var2.printStackTrace();
         return null;
      }
   }

   private void initComponents() {
      this.titleImageLabel = new JLabel();
      this.jPanel1 = new JPanel();
      this.jLabel1 = new JLabel();
      this.jTextField1 = new JTextField();
      this.jLabel2 = new JLabel();
      this.jTextField2 = new JTextField();
      this.jLabel3 = new JLabel();
      this.jLabel4 = new JLabel();
      this.jLabel5 = new JLabel();
      this.jTextField3 = new JTextField();
      this.jCheckBox1 = new JCheckBox();
      this.jLabel6 = new JLabel();
      this.jPanel2 = new JPanel();
      this.jSeparator1 = new JSeparator();
      this.jButton1 = new JButton();
      this.setDefaultCloseOperation(2);
      this.setTitle(serverStatusTitle);
      this.titleImageLabel.setHorizontalAlignment(0);
      this.titleImageLabel.setIcon(new ImageIcon("..\\images\\title.jpg"));
      this.titleImageLabel.setHorizontalTextPosition(0);
      this.titleImageLabel.setIconTextGap(0);
      this.titleImageLabel.setPreferredSize(new Dimension(0, 60));
      this.getContentPane().add(this.titleImageLabel, "North");
      this.jPanel1.setLayout(new GridBagLayout());
      ADSResourceBundle rb = null;

      try {
         if (System.getProperty("java.i18n.resource.system_baseName") != null) {
            rb = I18N.getSystemInstance().getSystemBundle();
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      this.jLabel1.setHorizontalAlignment(4);
      this.jLabel1.setText(rb != null && rb.containsKey("ads.system.trayicon.server_name") ? rb.getString("ads.system.trayicon.server_name") : "Server Name");
      GridBagConstraints gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jLabel1, gridBagConstraints);
      this.jTextField1.setEditable(false);
      this.jTextField1.setText(this.getServerName());
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jTextField1, gridBagConstraints);
      this.jLabel2.setHorizontalAlignment(4);
      this.jLabel2
         .setText(rb != null && rb.containsKey("ads.system.trayicon.ip_address") ? rb.getString("ads.system.trayicon.ip_address") : "Server IpAddress");
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 0;
      gridBagConstraints.gridy = 1;
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jLabel2, gridBagConstraints);
      this.jTextField2.setEditable(false);
      this.jTextField2.setText(this.getServerIP());
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 1;
      gridBagConstraints.gridy = 1;
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jTextField2, gridBagConstraints);
      this.jLabel3.setHorizontalAlignment(4);
      this.jLabel3
         .setText(rb != null && rb.containsKey("ads.system.trayicon.server_status") ? rb.getString("ads.system.trayicon.server_status") : "Server Status");
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 0;
      gridBagConstraints.gridy = 3;
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jLabel3, gridBagConstraints);
      this.jLabel4.setForeground(new Color(0, 150, 0));
      this.jLabel4.setText(productRunning);
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 1;
      gridBagConstraints.gridy = 3;
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jLabel4, gridBagConstraints);
      this.jLabel5.setHorizontalAlignment(4);
      this.jLabel5.setText(rb != null && rb.containsKey("ads.system.trayicon.client") ? rb.getString("ads.system.trayicon.client") : "Client ");
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 0;
      gridBagConstraints.gridy = 2;
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jLabel5, gridBagConstraints);
      this.jTextField3.setEditable(false);
      this.jTextField3.setText("jTextField3");
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 1;
      gridBagConstraints.gridy = 2;
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jTextField3, gridBagConstraints);
      this.jCheckBox1.setSelected(true);
      this.jCheckBox1
         .setToolTipText(
            rb != null && rb.containsKey("ads.system.trayicon.check_box")
               ? MessageFormat.format(rb.getString("ads.system.trayicon.check_box"), productDisplayName)
               : "Check the checkbox if you want to Start " + productDisplayName + " at windows startup"
         );
      this.jCheckBox1.setHorizontalAlignment(4);
      this.jCheckBox1.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            ServerStatus.this.jCheckBox1ActionPerformed(evt);
         }
      });
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 0;
      gridBagConstraints.gridy = 4;
      gridBagConstraints.fill = 1;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jCheckBox1, gridBagConstraints);
      this.jLabel6
         .setText(
            rb != null && rb.containsKey("ads.system.trayicon.start_automatic")
               ? MessageFormat.format(rb.getString("ads.system.trayicon.start_automatic"), productDisplayName)
               : "Start " + productDisplayName + " automatically at windows startup"
         );
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 1;
      gridBagConstraints.gridy = 4;
      gridBagConstraints.fill = 1;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jLabel6, gridBagConstraints);
      this.getContentPane().add(this.jPanel1, "Center");
      this.jPanel2.setLayout(new GridBagLayout());
      this.jPanel2.setPreferredSize(new Dimension(10, 50));
      this.jSeparator1.setOpaque(true);
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(0, 5, 0, 5);
      this.jPanel2.add(this.jSeparator1, gridBagConstraints);
      this.jButton1.setText(rb != null && rb.containsKey("ads.system.trayicon.close") ? rb.getString("ads.system.trayicon.close") : "Close");
      this.jButton1.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            ServerStatus.this.jButton1ActionPerformed(evt);
         }
      });
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 0;
      gridBagConstraints.gridy = 1;
      gridBagConstraints.fill = 3;
      gridBagConstraints.anchor = 13;
      gridBagConstraints.insets = new Insets(5, 5, 0, 20);
      this.jPanel2.add(this.jButton1, gridBagConstraints);
      this.getContentPane().add(this.jPanel2, "South");
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      this.setBounds((screenSize.width - 455) / 2, (screenSize.height - 327) / 2, 455, 327);
   }

   private void jCheckBox1ActionPerformed(ActionEvent evt) {
      try {
         if (this.jCheckBox1.isSelected()) {
            String command = "cscript auto.vbs";
            Runtime.getRuntime().exec(command, null, new File(productLocation));
         } else {
            String command = "cscript man.vbs";
            Runtime.getRuntime().exec(command, null, new File(productLocation));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
         throw new RuntimeException("Exception occured while trying to change ADSM server startup type ", var3);
      }
   }

   private void jButton1ActionPerformed(ActionEvent evt) {
      try {
         this.setVisible(false);
         TrayIconHandler.setServerRunningStatus(true);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void main(String[] args) {
      EventQueue.invokeLater(new Runnable() {
         @Override
         public void run() {
            new ServerStatus(new JFrame(), true);
         }
      });
   }
}
