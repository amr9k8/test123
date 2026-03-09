package com.manageengine.ads.fw.util.virtualip;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.util.CommonUtil;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFormattedTextField;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.border.TitledBorder;

public class BindIPAddress extends JDialog {
   public static String productName;
   ADSResourceBundle i18n = ConfigureVirtualIP.getADSResourceBundle();
   private JPanel jPanel1;
   private JPanel jPanel2;
   private JSeparator jSeparator1;
   private JComboBox address;
   private JFormattedTextField httpPort;
   private JFormattedTextField httpsPort;
   private JLabel jLabel1;
   private JLabel jLabel2;
   private JLabel jLabel3;
   private JLabel jLabel4;
   private JButton save;

   public BindIPAddress(Frame parent, boolean modal) {
      super(parent, modal);
      this.initComponents();
   }

   private void initComponents() {
      this.jPanel1 = new JPanel();
      this.jPanel2 = new JPanel();
      this.jSeparator1 = new JSeparator();
      this.jLabel1 = new JLabel();
      this.jLabel2 = new JLabel();
      this.httpPort = new JFormattedTextField();
      this.jLabel3 = new JLabel();
      this.httpsPort = new JFormattedTextField();
      this.save = new JButton();
      this.jLabel4 = new JLabel();
      this.address = new JComboBox();
      this.setTitle(productName);
      this.jPanel1.setLayout(new GridBagLayout());
      this.jPanel1
         .setBorder(BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(), this.i18n.getString("ads.fw.util.virtualip.virtual_ip_binding")));
      ((TitledBorder)this.jPanel1.getBorder()).setTitleFont(new Font("Tahoma", 1, 18));
      this.jLabel1.setHorizontalAlignment(0);
      this.jLabel1.setText(this.i18n.getString("ads.fw.util.virtualip.select_ip_address"));
      this.jLabel1.setFont(new Font("Tahoma", 0, 16));
      GridBagConstraints constraints = new GridBagConstraints();
      constraints.fill = 1;
      constraints.weightx = 0.5;
      constraints.insets = new Insets(10, 10, 10, 10);
      this.jPanel1.add(this.jLabel1, constraints);
      this.address.setFont(new Font("Tahoma", 0, 16));
      this.address.setModel(new DefaultComboBoxModel<>(getIPV4Addresses()));
      this.address.setPreferredSize(new Dimension(1, 36));
      constraints = new GridBagConstraints();
      constraints.fill = 1;
      constraints.weightx = 0.5;
      constraints.insets = new Insets(10, 10, 10, 10);
      this.jPanel1.add(this.address, constraints);
      this.jLabel2.setHorizontalAlignment(0);
      this.jLabel2.setText(this.i18n.getString("ads.fw.util.virtualip.enter_http_port"));
      this.jLabel2.setFont(new Font("Tahoma", 0, 14));
      constraints = new GridBagConstraints();
      constraints.gridx = 0;
      constraints.gridy = 1;
      constraints.fill = 1;
      constraints.weightx = 0.5;
      constraints.insets = new Insets(10, 10, 10, 10);
      this.jPanel1.add(this.jLabel2, constraints);
      this.httpPort.setPreferredSize(new Dimension(1, 36));
      this.httpPort.setFont(new Font("Tahoma", 0, 14));
      constraints = new GridBagConstraints();
      constraints.gridx = 1;
      constraints.gridy = 1;
      constraints.fill = 1;
      constraints.weightx = 0.5;
      constraints.insets = new Insets(10, 10, 10, 10);
      this.jPanel1.add(this.httpPort, constraints);
      this.jLabel3.setHorizontalAlignment(0);
      this.jLabel3.setText(this.i18n.getString("ads.fw.util.virtualip.enter_https_port"));
      this.jLabel3.setFont(new Font("Tahoma", 0, 14));
      constraints = new GridBagConstraints();
      constraints.gridx = 0;
      constraints.gridy = 2;
      constraints.fill = 1;
      constraints.weightx = 0.5;
      constraints.insets = new Insets(10, 10, 10, 10);
      this.jPanel1.add(this.jLabel3, constraints);
      constraints = new GridBagConstraints();
      constraints.gridx = 1;
      constraints.gridy = 2;
      constraints.fill = 1;
      constraints.weightx = 0.5;
      constraints.insets = new Insets(10, 10, 10, 10);
      this.httpsPort.setFont(new Font("Tahoma", 0, 14));
      this.httpsPort.setPreferredSize(new Dimension(1, 36));
      this.jPanel1.add(this.httpsPort, constraints);
      this.getContentPane().add(this.jPanel1, "Center");
      this.jPanel2.setLayout(new GridBagLayout());
      constraints = new GridBagConstraints();
      constraints.gridwidth = 2;
      constraints.anchor = 10;
      constraints.insets = new Insets(0, 5, 5, 0);
      this.jLabel4.setFont(new Font("Tahoma", 2, 14));
      this.jLabel4.setForeground(new Color(102, 102, 102));
      this.jLabel4.setText(this.i18n.getString("ads.fw.util.virtualip.reflected_only_on_server_restart"));
      this.jPanel2.add(this.jLabel4, constraints);
      this.jSeparator1.setOpaque(true);
      constraints = new GridBagConstraints();
      constraints.fill = 1;
      constraints.weightx = 0.5;
      constraints.gridx = 0;
      constraints.gridy = 1;
      constraints.insets = new Insets(0, 5, 0, 5);
      this.jPanel2.add(this.jSeparator1, constraints);
      this.save.setFont(new Font("Tahoma", 0, 18));
      this.save.setText(this.i18n.getString("ads.fw.util.virtualip.save"));
      this.save.addActionListener(new ActionListener() {
         @Override
         public void actionPerformed(ActionEvent evt) {
            BindIPAddress.this.actionPerformed(evt);
         }
      });
      this.jPanel2.setPreferredSize(new Dimension(15, 80));
      this.save.setHorizontalAlignment(4);
      constraints = new GridBagConstraints();
      constraints.gridx = 0;
      constraints.gridy = 2;
      constraints.fill = 3;
      constraints.anchor = 10;
      constraints.insets = new Insets(8, 5, 0, 5);
      this.jPanel2.add(this.save, constraints);
      this.getContentPane().add(this.jPanel2, "South");
      if (!ConfigureVirtualIP.isHttpsEnabled()) {
         this.jLabel3.setVisible(false);
         this.httpsPort.setVisible(false);
      }

      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      this.setBounds((screenSize.width - 400) / 2, (screenSize.height - 300) / 2, 650, 360);
   }

   private void actionPerformed(ActionEvent evt) {
      String portHttp = null;
      String portHttps = null;
      String message = null;
      String ip = (String)this.address.getSelectedItem();
      if (!this.httpPort.getText().equals("") && (!this.httpsPort.isVisible() || !this.httpsPort.getText().equals(""))) {
         portHttp = this.httpPort.getText().trim();
         portHttps = this.httpsPort.isVisible() ? this.httpsPort.getText().trim() : null;

         try {
            Long.parseLong(portHttp);
            if (portHttps != null) {
               Long.parseLong(portHttps);
            }

            if (portHttp.equals(portHttps)) {
               message = this.i18n.getString("ads.fw.util.virtualip.given_same_port_numbers");
            }
         } catch (NumberFormatException var7) {
            message = this.i18n.getString("ads.fw.util.virtualip.given_non_numeric_value");
         }
      } else {
         message = this.i18n.getString("ads.fw.util.virtualip.port_fields_empty");
      }

      if (message == null) {
         try {
            ConfigureVirtualIP.updateConfFiles(ip, portHttp, portHttps);
            int res = JOptionPane.showOptionDialog(
               null,
               this.i18n.getString("ads.fw.util.virtualip.virtual_ip_mapped"),
               this.i18n.getString("ads.fw.util.virtualip.virtual_ip_binding"),
               -1,
               1,
               null,
               null,
               null
            );
            if (res == 0 || res == -1) {
               System.exit(0);
            }
         } catch (Exception var8) {
            JOptionPane.showMessageDialog(null, var8.getMessage(), this.i18n.getString("ads.fw.util.virtualip.virtual_ip_binding"), 0);
         }
      } else {
         JOptionPane.showMessageDialog(null, message, this.i18n.getString("ads.fw.util.virtualip.virtual_ip_binding"), 0);
      }
   }

   public static void main(String[] args) {
      EventQueue.invokeLater(new Runnable() {
         @Override
         public void run() {
            BindIPAddress.productName = CommonUtil.getProductName();
            new BindIPAddress(new JFrame(), true).setVisible(true);
         }
      });
   }

   private static String[] getIPV4Addresses() {
      try {
         InetAddress localhost = InetAddress.getByName("127.0.0.1");
         Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
         ArrayList<String> ipList = new ArrayList<>();

         while (interfaces.hasMoreElements()) {
            NetworkInterface ifc = interfaces.nextElement();
            Enumeration<InetAddress> addressesOfAnInterface = ifc.getInetAddresses();

            while (addressesOfAnInterface.hasMoreElements()) {
               InetAddress address = addressesOfAnInterface.nextElement();
               if (!address.equals(localhost) && !address.toString().contains(":")) {
                  ipList.add(address.getHostAddress());
               }
            }
         }

         return ipList.toArray(new String[ipList.size()]);
      } catch (Exception var6) {
         var6.printStackTrace();
         return null;
      }
   }
}
