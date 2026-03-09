package com.adventnet.sym.adsm.start;

import com.adventnet.start.InvokeClass;
import com.adventnet.sym.adsm.common.server.i18n.SystemResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.SystemResourceBundleHandler;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseUtil;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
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
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.UnknownHostException;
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

public class ADSMStatus extends JDialog implements InvokeClass {
   private int webPort = 8888;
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

   public ADSMStatus() {
      this(new JFrame(), false);
      System.out.println("Init ADSMStatus");
   }

   public ADSMStatus(Frame parent, boolean modal) {
      super(parent, modal);
      this.initComponents();
   }

   @Override
   public void executeProgram(Properties additionalParams, String[] args) {
      System.out.println("SetVisible ADSMStatus");
      int webPort = SDInstallUtil.getWebServerPort(additionalParams.getProperty("WebServerPortFileName"));
      String serverAddr = this.getServerName() + ":" + new Integer(webPort).toString();
      this.jTextField3.setText(serverAddr);

      try {
         String command = "cscript status.vbs";
         Process p = null;
         String commandOutput = "";
         p = Runtime.getRuntime().exec(command);
         BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
         String str = null;

         while ((str = br.readLine()) != null) {
            commandOutput = str;
         }

         p.waitFor();
         System.out.println("The status is ::::" + commandOutput);
         if (commandOutput.equalsIgnoreCase("Auto")) {
            this.jCheckBox1.setSelected(true);
         } else {
            this.jCheckBox1.setSelected(false);
         }
      } catch (Exception var10) {
         throw new RuntimeException("Exception occurred while trying to find server status", var10);
      }

      this.setVisible(true);
   }

   private String getServerIP() {
      try {
         InetAddress localHost = InetAddress.getLocalHost();
         return localHost.getHostAddress();
      } catch (UnknownHostException var2) {
         return null;
      }
   }

   private String getServerName() {
      try {
         InetAddress localHost = InetAddress.getLocalHost();
         return localHost.getHostName();
      } catch (UnknownHostException var2) {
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
      Properties productDetails = LicenseUtil.getProductDetails();
      this.setTitle(productDetails.getProperty("product.name") + " " + productDetails.getProperty("product.version"));
      this.titleImageLabel.setHorizontalAlignment(0);
      this.titleImageLabel.setIcon(new ImageIcon("..\\images\\title.jpg"));
      this.titleImageLabel.setHorizontalTextPosition(0);
      this.titleImageLabel.setIconTextGap(0);
      this.titleImageLabel.setPreferredSize(new Dimension(0, 60));
      this.getContentPane().add(this.titleImageLabel, "North");
      this.jPanel1.setLayout(new GridBagLayout());
      if (System.getProperty("SERVER_HOME") == null) {
         System.setProperty("SERVER_HOME", "../");
      }

      SystemResourceBundle rb = new SystemResourceBundleHandler().getLocalizedBuildBundle();
      this.jLabel1.setHorizontalAlignment(4);
      this.jLabel1.setText(rb.getString("adssp.tray.icon.server_name"));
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
      this.jLabel2.setText(rb.getString("adssp.tray.icon.ip_address"));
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
      this.jLabel3.setText(rb.getString("adssp.tray.icon.server_status"));
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 0;
      gridBagConstraints.gridy = 3;
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jLabel3, gridBagConstraints);
      this.jLabel4.setForeground(new Color(0, 150, 0));
      this.jLabel4.setText(rb.getString("adssp.tray.icon.server_Running"));
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 1;
      gridBagConstraints.gridy = 3;
      gridBagConstraints.fill = 1;
      gridBagConstraints.weightx = 1.0;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jLabel4, gridBagConstraints);
      this.jLabel5.setHorizontalAlignment(4);
      this.jLabel5.setText(rb.getString("adssp.tray.icon.Client"));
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
      this.jCheckBox1.setToolTipText(rb.getString("adssp.tray.icon.check_box"));
      this.jCheckBox1.setHorizontalAlignment(4);
      this.jCheckBox1.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            ADSMStatus.this.jCheckBox1ActionPerformed(evt);
         }
      });
      gridBagConstraints = new GridBagConstraints();
      gridBagConstraints.gridx = 0;
      gridBagConstraints.gridy = 4;
      gridBagConstraints.fill = 1;
      gridBagConstraints.insets = new Insets(5, 5, 5, 5);
      this.jPanel1.add(this.jCheckBox1, gridBagConstraints);
      this.jLabel6.setText(rb.getString("adssp.tray.icon.star_automatic"));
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
      this.jButton1.setText(rb.getString("Close"));
      this.jButton1.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            ADSMStatus.this.jButton1ActionPerformed(evt);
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
            System.out.println("Checkbox is checked");
            new ProcessBuilder("cscript", "auto.vbs").start();
         } else {
            System.out.println("Checkbox is unchecked");
            new ProcessBuilder("cscript", "man.vbs").start();
         }
      } catch (Exception var3) {
         throw new RuntimeException("Exception occured while trying to change ADSM server startup type ", var3);
      }
   }

   private void jButton1ActionPerformed(ActionEvent evt) {
      this.setVisible(false);
   }

   public static void main(String[] args) {
      EventQueue.invokeLater(new Runnable() {
         @Override
         public void run() {
            new ADSMStatus(new JFrame(), true).setVisible(true);
         }
      });
   }
}
