package com.adventnet.start;

import com.jeans.trayicon.TrayIconPopup;
import com.jeans.trayicon.TrayIconPopupSimpleItem;
import com.jeans.trayicon.WindowsTrayIcon;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JFrame;
import javax.swing.UIManager;
import org.tanukisoftware.wrapper.WrapperManager;

public class ProductTrayIcon extends ProductStarter {
   private static WindowsTrayIcon trayIcon;
   private static final JFrame DUMMY_FRAME = new JFrame();
   Properties trayIconProps;
   boolean processInProgress;
   ArrayList menuItems = new ArrayList();
   private static Image enableIcon;
   private static Image disableIcon;

   public ProductTrayIcon(String processInfoFileName) throws Exception {
      super(processInfoFileName);
      this.trayIconProps = trayIconInfoParser.getTrayIconInfo();
      logger.log(Level.INFO, "trayIconProps " + this.trayIconProps);
      UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
      enableIcon = StartupUtil.loadImage(this.trayIconProps.getProperty("EnableIcon"));
      disableIcon = StartupUtil.loadImage(this.trayIconProps.getProperty("DisableIcon"));
      DUMMY_FRAME.setIconImage(enableIcon);
      String application_name = this.trayIconProps.getProperty("ApplicationName");
      logger.log(Level.INFO, "application_name  " + application_name);
   }

   public void startAndRun() {
      try {
         this.executeProcess(this.trayIconProps.getProperty("MainProcess"));
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void setProcessInProgress(boolean progress) {
      logger.log(Level.INFO, "setProcessInProgress  " + progress);

      try {
         this.processInProgress = progress;
         if (progress) {
            trayIcon.setImage(disableIcon, 16, 16);
         } else {
            trayIcon.setImage(enableIcon, 16, 16);
         }

         for (ProductTrayIcon.TrayIconPopupProcessItem trayIconPopupItem : this.menuItems) {
            trayIconPopupItem.setEnabled(!progress);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public TrayIconPopup makePopup(ActionListener til) {
      TrayIconPopup popup = new TrayIconPopup();

      try {
         ArrayList menus = (ArrayList)this.trayIconProps.get("Menu");
         String defaultMenuItemId = this.trayIconProps.getProperty("DefaultMenuItem");

         for (Properties trayIconMenuItemMap : menus) {
            String id = trayIconMenuItemMap.getProperty("Id");
            String menuName = trayIconMenuItemMap.getProperty("DisplayName");
            String rp = trayIconMenuItemMap.getProperty("RunProcess");
            ProductTrayIcon.TrayIconPopupProcessItem menuItem = new ProductTrayIcon.TrayIconPopupProcessItem(menuName);
            if (defaultMenuItemId.equals(id)) {
               menuItem.setDefault(true);
            }

            menuItem.addActionListener(til);
            logger.log(Level.INFO, "menuName " + menuName + " RunProcess " + rp);
            menuItem.setRunProcess(rp);
            popup.addMenuItem(menuItem);
            this.menuItems.add(menuItem);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return popup;
   }

   public static void cleanTray() {
      if (trayIcon != null) {
         trayIcon.freeIcon();
         WindowsTrayIcon.cleanUp();
      }
   }

   public static void main(String[] args) {
      try {
         Logger logger1 = Logger.getLogger("StartLog");
         StartupUtil.getInstance().initSystemStreams("trayicon");
         if (args.length < 1) {
            logger1.log(Level.INFO, "Useage : java ProductTrayIcon <relative path of conf file from 'product.home' system property> ");
            System.exit(0);
         }

         String productHome = System.getProperty("product.home");
         if (productHome == null) {
            logger1.log(Level.INFO, "Set 'product.home' system property.  ");
            System.exit(0);
         }

         logger1.log(Level.INFO, "The 'product.home' system property.  " + productHome);
         if (checkAlreadyRunning(productHome)) {
            WrapperManager.log(5, "Another Instance Running");
            System.exit(0);
         }

         String processInfoFileName = productHome + File.separator + args[0];
         logger1.log(Level.INFO, "processInfoFileName " + processInfoFileName);
         if (!new File(processInfoFileName).exists()) {
            logger1.log(Level.INFO, "Wrong ProcessInfo conf File. Using default ProcessInfo File  ");
            processInfoFileName = productHome + File.separator + "conf/TrayIconInfo.xml";
         }

         logger1.log(Level.INFO, "processInfoFileName file exists  ");
         ProductTrayIcon opcTrayIcon = new ProductTrayIcon(processInfoFileName);
         opcTrayIcon.startAndRun();
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   private static boolean checkAlreadyRunning(String homeDir) {
      try {
         FileChannel fChannel = new RandomAccessFile(new File(homeDir, "bin" + File.separator + "product.lock"), "rw").getChannel();
         return fChannel.tryLock() == null;
      } catch (Exception var2) {
         var2.printStackTrace();
         return true;
      }
   }

   class TrayIconListner implements ActionListener {
      String runProcess = null;

      @Override
      public void actionPerformed(ActionEvent ae) {
         if (!ProductTrayIcon.this.processInProgress) {
            Object obj = ae.getSource();
            if (obj instanceof ProductTrayIcon.TrayIconPopupProcessItem) {
               ProductTrayIcon.TrayIconPopupProcessItem menuItem = (ProductTrayIcon.TrayIconPopupProcessItem)obj;
               String menuItemName = menuItem.getName();
               this.runProcess = menuItem.getRunProcess();
               ProductStarter.logger.log(Level.INFO, "MenuItemName " + menuItemName + " runProcess " + this.runProcess);
               if (this.runProcess != null) {
                  ProductTrayIcon.this.executeProcess(this.runProcess);
               }
            }
         }
      }
   }

   class TrayIconMouseListener implements MouseListener {
      @Override
      public void mouseClicked(MouseEvent event) {
      }

      @Override
      public void mouseEntered(MouseEvent event) {
      }

      @Override
      public void mouseExited(MouseEvent event) {
      }

      @Override
      public void mousePressed(MouseEvent event) {
         if (!ProductTrayIcon.this.processInProgress) {
            if (event.getClickCount() == 2) {
               ProductTrayIcon.this.executeProcess("ShowADSSPStatus");
            }
         }
      }

      @Override
      public void mouseReleased(MouseEvent event) {
      }
   }

   class TrayIconPopupProcessItem extends TrayIconPopupSimpleItem {
      private Class invokeClass;
      private String runProcess;

      TrayIconPopupProcessItem(String s) {
         super(s);
      }

      public String getRunProcess() {
         return this.runProcess;
      }

      public Class getInvokeClass() {
         return this.invokeClass;
      }

      public void setRunProcess(String runProcess) {
         this.runProcess = runProcess;
      }

      public void setInvokeClass(Class invokeClass) {
         this.invokeClass = invokeClass;
      }
   }
}
