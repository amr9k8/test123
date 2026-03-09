package com.manageengine.ads.startup.trayicon.process;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.startup.process.ExecutionDecider;
import com.manageengine.ads.startup.trayicon.TrayIconHandler;
import com.manageengine.ads.startup.util.ServerHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.text.MessageFormat;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.UIManager;
import org.json.JSONArray;
import org.json.JSONObject;

public class ServerShutdown extends JDialog implements ExecutionDecider {
   private boolean isTerminated;
   protected static Logger logger = Logger.getLogger("TrayIcon");
   private String currentProductURL = null;
   private static ADSResourceBundle rb = null;
   private JLabel jLabel1;
   private JProgressBar jProgressBar1;

   public ServerShutdown() {
      try {
         UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
      } catch (Exception var2) {
         throw new RuntimeException("Exception occured while trying to show shutdown status", var2);
      }
   }

   public ServerShutdown(Frame parent, boolean modal, Properties additionalParams) {
      super(parent, modal);

      try {
         UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
      } catch (Exception var9) {
         throw new RuntimeException("Exception occured while trying to show shutdown status", var9);
      }

      this.initComponents();
      this.setVisible(true);

      try {
         String productTagName = additionalParams.getProperty("ProductName");
         JSONArray productsRunning = TrayIconHandler.getAllTrayIconProducts();

         for (int i = 0; i < productsRunning.length(); i++) {
            JSONObject jsonProduct = productsRunning.getJSONObject(i);
            String product = jsonProduct.optString("TAG_NAME", null);
            if (product.equalsIgnoreCase(productTagName)) {
               this.currentProductURL = jsonProduct.optString("PRODUCT_URL", null);
               break;
            }
         }

         Thread showShutDownStatusThread = new Thread("ShowShutDownStatusThread") {
            @Override
            public void run() {
               try {
                  while (!ServerShutdown.this.isTerminated) {
                     ServerShutdown.this.terminated();
                     Thread.sleep(200L);
                     ServerShutdown.this.jLabel1.setText(ServerShutdown.this.jLabel1.getText() + ".");
                     ServerShutdown.this.jProgressBar1.setValue(ServerShutdown.this.jProgressBar1.getValue() + 3);
                  }
               } catch (Exception var2) {
                  ServerShutdown.logger.log(Level.SEVERE, "Thread Message " + var2.getMessage(), (Throwable)var2);
                  var2.printStackTrace();
               }
            }
         };
         showShutDownStatusThread.start();
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
         this.dispose();
      }
   }

   public boolean processOutput(String op) {
      return false;
   }

   public boolean processError(String op) {
      return false;
   }

   public void endStringReached() {
   }

   public void terminated() {
      if (this.currentProductURL != null && !ServerHandler.isServerAlreadyRunning(this.currentProductURL)) {
         this.isTerminated = true;
         this.dispose();
      }
   }

   private void initComponents() {
      this.jProgressBar1 = new JProgressBar();
      this.jLabel1 = new JLabel();
      this.setDefaultCloseOperation(2);
      this.setTitle(rb != null && rb.containsKey("ads.system.trayicon.shutting_down") ? rb.getString("ads.system.trayicon.shutting_down") : "Shutting down..");
      this.getContentPane().add(this.jProgressBar1, "Center");
      this.jLabel1
         .setText(rb != null && rb.containsKey("ads.system.trayicon.shutting_down") ? rb.getString("ads.system.trayicon.shutting_down") : "Shutting down..");
      this.jLabel1.setPreferredSize(new Dimension(34, 25));
      this.getContentPane().add(this.jLabel1, "North");
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      this.setBounds((screenSize.width - 300) / 2, (screenSize.height - 80) / 2, 300, 80);
   }

   public static void main(String[] args) {
      EventQueue.invokeLater(new Runnable() {
         @Override
         public void run() {
            new ServerShutdown(new JFrame(), true, null).setVisible(true);
         }
      });
   }

   @Override
   public boolean canExecute(Properties additionalParams) {
      boolean check = false;

      try {
         if (System.getProperty("java.i18n.resource.system_baseName") != null) {
            rb = I18N.getSystemInstance().getSystemBundle();
         }

         String shutdownTitle = additionalParams.getProperty("shutdownTitle");
         String shutdownMessage = additionalParams.getProperty("shutdownConfirmationMessage");
         String productTagName = additionalParams.getProperty("ProductName");
         String productLocation = TrayIconHandler.getInstallationLocation(productTagName);
         String productDetailFile = productLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
         String productDisplayName = StartupUtil.getProductDetails("DISPLAY_NAME", productDetailFile);
         productDisplayName = productDisplayName == null ? productTagName : productDisplayName;
         logger.log(Level.INFO, "Prompt for shutDown of product " + productTagName);
         TrayIconHandler.setShutdown(false);
         shutdownTitle = rb != null
            ? (
               rb.containsKey(shutdownTitle)
                  ? MessageFormat.format(rb.getString(shutdownTitle), productDisplayName)
                  : shutdownTitle.replace("Product", productDisplayName)
            )
            : "Confirm Shutdown";
         shutdownMessage = rb != null
            ? (
               rb.containsKey(shutdownMessage)
                  ? MessageFormat.format(rb.getString(shutdownMessage), productDisplayName)
                  : shutdownMessage.replace("Product", productDisplayName)
            )
            : "This will shutdown " + productDisplayName + ". Do you want to continue?";
         String yes = rb != null && rb.containsKey("ads.system.trayicon.confirm_shutdown") ? rb.getString("ads.system.trayicon.confirm_shutdown") : "Yes";
         String no = rb != null && rb.containsKey("ads.system.trayicon.cancel_shutdown") ? rb.getString("ads.system.trayicon.cancel_shutdown") : "No";
         JOptionPane jop = new JOptionPane(shutdownMessage);
         int i = JOptionPane.showOptionDialog(new JFrame(), shutdownMessage, shutdownTitle, 2, 1, null, new String[]{yes, no}, yes);
         if (i != 0) {
            logger.log(Level.INFO, "ShutDown cancelled for product " + productTagName);
            check = false;
         } else {
            logger.log(Level.INFO, "Shutting Down product " + productTagName);
            check = true;
         }

         TrayIconHandler.setShutdown(true);
         logger.log(Level.INFO, "Returning value " + check);
         if (check) {
            new ServerShutdown(new JFrame(), false, additionalParams);
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
      }

      return check;
   }

   class NewOkCancelDialog extends JDialog {
      public static final boolean RET_CANCEL = false;
      public static final boolean RET_OK = true;
      private JPanel buttonPanel;
      private JButton cancelButton;
      private JLabel jLabel1;
      private JButton okButton;
      private boolean returnStatus = false;

      public NewOkCancelDialog(Frame parent, boolean modal) {
         super(parent, modal);
         this.initComponents();
      }

      public boolean getReturnStatus() {
         return this.returnStatus;
      }

      private void initComponents() {
         this.buttonPanel = new JPanel();
         this.okButton = new JButton();
         this.cancelButton = new JButton();
         this.jLabel1 = new JLabel();
         this.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent evt) {
               NewOkCancelDialog.this.closeDialog(evt);
            }
         });
         this.buttonPanel.setLayout(new FlowLayout(2));
         this.okButton.setText("Yes");
         this.okButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
               NewOkCancelDialog.this.okButtonActionPerformed(evt);
            }
         });
         this.buttonPanel.add(this.okButton);
         this.cancelButton.setText("No");
         this.cancelButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
               NewOkCancelDialog.this.cancelButtonActionPerformed(evt);
            }
         });
         this.buttonPanel.add(this.cancelButton);
         this.getContentPane().add(this.buttonPanel, "South");
         this.jLabel1.setText("Do you really want to shutdown ADSM?");
         this.getContentPane().add(this.jLabel1, "Center");
         this.pack();
      }

      private void okButtonActionPerformed(ActionEvent evt) {
         this.doClose(true);
      }

      private void cancelButtonActionPerformed(ActionEvent evt) {
         this.doClose(false);
      }

      private void closeDialog(WindowEvent evt) {
         this.doClose(false);
      }

      private void doClose(boolean retStatus) {
         this.returnStatus = retStatus;
         this.setVisible(false);
         this.dispose();
      }
   }
}
