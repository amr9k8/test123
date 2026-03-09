package com.adventnet.sym.adsm.start;

import com.adventnet.start.OutputProcesser;
import com.adventnet.start.ProductTrayIcon;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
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

public class ShowShutdownStatus extends JDialog implements OutputProcesser {
   private boolean isTerminated;
   protected static Logger logger = Logger.getLogger("StartLog");
   private JLabel jLabel1;
   private JProgressBar jProgressBar1;

   public ShowShutdownStatus() {
      try {
         UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
      } catch (Exception var2) {
         throw new RuntimeException("Exception occured while trying to show shutdown status", var2);
      }
   }

   public ShowShutdownStatus(Frame parent, boolean modal, Properties additionalParams) {
      super(parent, modal);

      try {
         UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
      } catch (Exception var5) {
         throw new RuntimeException("Exception occured while trying to show shutdown status", var5);
      }

      this.initComponents();
      Thread showShutDownStatusThread = new Thread("ShowShutDownStatusThread") {
         @Override
         public void run() {
            while (!ShowShutdownStatus.this.isTerminated) {
               try {
                  Thread.sleep(200L);
               } catch (Exception var2) {
               }

               ShowShutdownStatus.this.jLabel1.setText(ShowShutdownStatus.this.jLabel1.getText() + ".");
               ShowShutdownStatus.this.jProgressBar1.setValue(ShowShutdownStatus.this.jProgressBar1.getValue() + 3);
            }
         }
      };
      showShutDownStatusThread.start();
      this.setVisible(true);
      ProductTrayIcon.cleanTray();
   }

   @Override
   public boolean processOutput(String op) {
      return false;
   }

   @Override
   public boolean processError(String op) {
      return false;
   }

   @Override
   public void endStringReached() {
   }

   @Override
   public void terminated() {
      this.isTerminated = true;
   }

   private void initComponents() {
      this.jProgressBar1 = new JProgressBar();
      this.jLabel1 = new JLabel();
      this.setDefaultCloseOperation(2);
      this.setTitle("Shutting down..");
      this.getContentPane().add(this.jProgressBar1, "Center");
      this.jLabel1.setText("Shutting down...");
      this.jLabel1.setPreferredSize(new Dimension(34, 25));
      this.getContentPane().add(this.jLabel1, "North");
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      this.setBounds((screenSize.width - 300) / 2, (screenSize.height - 80) / 2, 300, 80);
   }

   public static void main(String[] args) {
      EventQueue.invokeLater(new Runnable() {
         @Override
         public void run() {
            new ShowShutdownStatus(new JFrame(), true, null).setVisible(true);
         }
      });
   }

   @Override
   public boolean hasProcessStarted(Properties additionalParams) {
      JOptionPane jop = new JOptionPane("This will shutdown ADSelfService Plus.Do you want to continue?");
      int i = JOptionPane.showConfirmDialog(
         new JFrame(), "This will shutdown ADSelfService Plus.Do you want to continue?", "ManageEngine ADSelfService Plus: Confirm Shutdown", 2
      );
      boolean check = false;
      if (i != 2 && i != -1) {
         check = true;
      } else {
         check = false;
      }

      logger.log(Level.INFO, "Returning value " + new Boolean(check));
      if (check) {
         new ShowShutdownStatus(new JFrame(), false, additionalParams);
      }

      return !check;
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
