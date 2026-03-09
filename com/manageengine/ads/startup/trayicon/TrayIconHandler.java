package com.manageengine.ads.startup.trayicon;

import com.jeans.trayicon.TrayIconException;
import com.jeans.trayicon.TrayIconPopup;
import com.jeans.trayicon.TrayIconPopupSeparator;
import com.jeans.trayicon.TrayIconPopupSimpleItem;
import com.jeans.trayicon.WindowsTrayIcon;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.startup.process.ProcessHandler;
import com.manageengine.ads.startup.util.ConfigInfoParser;
import com.manageengine.ads.startup.util.RegistryUtil;
import com.manageengine.ads.startup.util.ServerHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JFrame;
import javax.swing.UIManager;
import org.apache.commons.io.monitor.FileAlterationListenerAdaptor;
import org.apache.commons.io.monitor.FileAlterationMonitor;
import org.apache.commons.io.monitor.FileAlterationObserver;
import org.json.JSONArray;
import org.json.JSONObject;

public class TrayIconHandler {
   private WindowsTrayIcon trayIcon;
   private final JFrame dummyFrame = new JFrame();
   private Properties trayIconProps;
   boolean processInProgress;
   private Image enableIcon;
   private Image disableIcon;
   protected TrayIconInfoParser trayIconInfoParser;
   protected static Logger logger = Logger.getLogger("TrayIcon");
   private String trayInfoFileName;
   private String processInfoFileName;
   private static String trayIconFile = File.separator + "conf" + File.separator + "TrayIconManager.xml";
   private JSONArray productsRunning = new JSONArray();
   private TrayIconHandler tray = null;
   private TrayIconHandler.TrayIconMouseListener tml = null;
   private TrayIconHandler.TrayIconListner til = null;
   private boolean isShutdown = true;
   private boolean runningServerStatus = true;
   private boolean isServiceRunning = false;
   private JSONObject trayiconDetails = null;
   private FileAlterationMonitor monitor = null;
   private int trayIconItems = 0;
   private static final String LOCK_FILE = ".." + File.separator + "bin" + File.separator + ".lock";
   private static final String PRODUCT_DETAIL = "product_detail.conf";
   private static HashMap<String, String> productInstallationLocationMap = new HashMap<>();
   private static TrayIconHandler[] trayIcons = null;
   private HashMap tagVsDispNames = new HashMap();

   public TrayIconHandler(Properties additionalParams, JSONObject trayIconDetails) {
      try {
         String productHome = additionalParams.getProperty("productHome");
         if (productHome == null) {
            logger.log(Level.INFO, "Set 'product.home' system property.");
            productHome = "..";
         }

         if (additionalParams.get("trayInfoFileName") == null || additionalParams.get("processInfoFileName") == null) {
            logger.log(Level.INFO, "Tray Info File Name or Product Info File Name or bot Missing");
            System.exit(0);
         }

         this.trayiconDetails = trayIconDetails;
         this.isServiceRunning = trayIconDetails.has("isServiceRunning") ? trayIconDetails.optBoolean("isServiceRunning", false) : false;
         this.trayInfoFileName = productHome + File.separator + (String)additionalParams.get("trayInfoFileName");
         this.processInfoFileName = (String)additionalParams.get("processInfoFileName");
         File file = new File(this.trayInfoFileName);
         if (!file.exists()) {
            logger.log(Level.INFO, "Wrong TrayInfo conf File. Using default TrayInfo File " + this.trayInfoFileName);
            this.trayInfoFileName = productHome + File.separator + "conf" + File.separator + "TrayIconInfo.xml";
         }

         if (this.trayIconInfoParser == null) {
            this.trayIconInfoParser = new TrayIconInfoParser(this.trayInfoFileName);
            this.trayIconProps = this.trayIconInfoParser.getTrayIconInfo();
            logger.log(Level.INFO, "trayIconProps " + this.trayIconProps);
         }

         String trayiconLibrary = this.trayiconDetails.optString("trayiconLibrary", null);
         String[] libList = trayiconLibrary.split(",");
         logger.log(Level.INFO, "Loading Library");

         for (String libToLoad : libList) {
            System.loadLibrary(libToLoad);
         }

         this.initTrayIcon();
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
         var11.printStackTrace();
      }
   }

   public JSONArray getTrayIconProducts() {
      return this.productsRunning;
   }

   public void setIsShutdown(boolean flag) throws Exception {
      this.isShutdown = flag;
      if (this.tray != null) {
         this.tray.startAndRun();
      }
   }

   public void setRunningServerStatus(boolean flag) throws Exception {
      this.runningServerStatus = flag;
      if (this.tray != null) {
         if (!flag) {
            logger.log(Level.INFO, "Displaying Server Status");
         } else {
            logger.log(Level.INFO, "Closing Server Status");
         }

         this.executeProgram();
      }
   }

   public void initTrayIcon() throws Exception {
      try {
         logger.log(Level.INFO, "initTrayIcon");
         UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
         this.enableIcon = StartupUtil.loadImage(this.trayIconProps.getProperty("EnableIcon"));
         this.disableIcon = StartupUtil.loadImage(this.trayIconProps.getProperty("DisableIcon"));
         this.dummyFrame.setIconImage(this.enableIcon);
         String applicationName = this.trayIconProps.getProperty("ApplicationName");
         logger.log(Level.INFO, "applicationName  " + applicationName);
         logger.log(Level.INFO, "application running : " + WindowsTrayIcon.isRunning(applicationName));
         if (WindowsTrayIcon.isRunning(applicationName)) {
            logger.log(Level.INFO, "TrayIcon " + applicationName + " is already Running. Exiting process");
            System.exit(0);
         }

         logger.log(Level.INFO, "Starting TrayIcon " + applicationName);
         WindowsTrayIcon.initTrayIcon(applicationName);
         this.trayIcon = new WindowsTrayIcon(this.disableIcon, 16, 16);
         this.trayIcon.setVisible(true);
         this.setProcessInProgress(true);
      } catch (TrayIconException var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
         var2.printStackTrace();
      } catch (InterruptedException var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         var3.printStackTrace();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
         var4.printStackTrace();
      }
   }

   public void startAndRun() {
      try {
         if (this.til == null) {
            this.til = new TrayIconHandler.TrayIconListner();
         }

         if (this.tml == null) {
            this.tml = new TrayIconHandler.TrayIconMouseListener();
            this.trayIcon.addMouseListener(this.tml);
         }

         this.trayIcon.addActionListener(this.til);
         this.trayIcon.setPopup(this.makePopup(this.til));
         this.trayIcon.setToolTipText(this.trayIconProps.getProperty("ToolTipText"));
         WindowsTrayIcon.keepAlive();
         this.setProcessInProgress(false);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
         var2.printStackTrace();
      }
   }

   public void setProcessInProgress(boolean progress) {
      logger.log(Level.INFO, "setProcessInProgress  " + progress);

      try {
         if (Thread.currentThread().isInterrupted()) {
            Thread.interrupted();
            logger.log(Level.FINE, "The interrupt flag has been cleared");
         }

         this.processInProgress = progress;
         if (progress) {
            this.trayIcon.setImage(this.disableIcon, 16, 16);
         } else {
            this.trayIcon.setImage(this.enableIcon, 16, 16);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         var3.printStackTrace();
      }
   }

   public TrayIconPopup makePopup(ActionListener til) {
      TrayIconPopup mainPopup = new TrayIconPopup();

      try {
         ArrayList menus = (ArrayList)this.trayIconProps.get("Menu");
         String defaultMenuItemId = this.trayIconProps.getProperty("DefaultMenuItem");

         for (int i = 0; i < this.productsRunning.length(); i++) {
            JSONObject jsonProduct = this.productsRunning.getJSONObject(i);
            String productTagName = jsonProduct.optString("TAG_NAME", null);
            String productDisplayName = jsonProduct.optString("DISPLAY_NAME", null);
            boolean isRunning = jsonProduct.getBoolean("IS_RUNNING");
            if (!jsonProduct.optString("TAG_NAME").equals(StartupUtil.getProductDetails("TAG_NAME"))) {
               if (!jsonProduct.getBoolean("IS_SINGLE_TRAYICON")) {
                  logger.log(Level.INFO, "Parent Product not Integrated with Latest Product " + productTagName);
                  continue;
               }

               if (jsonProduct.getBoolean("IS_HA_ENABLED")) {
                  logger.log(Level.INFO, "Parent Product integrated with HA Enabled Product " + productTagName);
                  continue;
               }
            }

            TrayIconPopup popup = new TrayIconPopup(productDisplayName);

            for (Properties trayIconMenuItemMap : menus) {
               String id = trayIconMenuItemMap.getProperty("Id");
               String menuName = trayIconMenuItemMap.getProperty("DisplayName");
               String rp = trayIconMenuItemMap.getProperty("RunProcess");
               TrayIconHandler.TrayIconPopupProcessItem menuItem = new TrayIconHandler.TrayIconPopupProcessItem(menuName);
               if (id.equalsIgnoreCase("Status")) {
                  menuItem.setEnabled(true);
               }

               if (id.equalsIgnoreCase("StartServer")) {
                  menuItem.setEnabled(!isRunning);
                  menuItem.setDefault(!isRunning);
               }

               if (defaultMenuItemId.equalsIgnoreCase(id)) {
                  menuItem.setDefault(isRunning);
                  menuItem.setEnabled(isRunning);
               }

               if (id.equalsIgnoreCase("ShutDownServer")) {
                  menuItem.setEnabled(isRunning && this.isShutdown);
               }

               menuItem.addActionListener(til);
               logger.log(Level.INFO, "menuName " + menuName + " RunProcess " + rp + " Product " + productTagName + " isRunning " + isRunning);
               menuItem.setRunProcess(rp);
               menuItem.setProductDisplayName(productDisplayName);
               menuItem.setProductTagName(productTagName);
               popup.addMenuItem(menuItem);
            }

            if (this.trayIconItems == 1) {
               mainPopup = popup;
            } else {
               mainPopup.addMenuItem(popup);
               if (productTagName.equalsIgnoreCase(this.trayiconDetails.optString("parentProduct", null))) {
                  mainPopup.addMenuItem(new TrayIconPopupSeparator());
               }
            }
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
         var17.printStackTrace();
      }

      return mainPopup;
   }

   public void cleanTray() {
      if (this.trayIcon != null) {
         this.trayIcon.freeIcon();
         WindowsTrayIcon.cleanUp();
      }
   }

   public boolean isProductIntegrated() throws Exception {
      String products = StartupUtil.getProductDetails("INTEGRATED_PRODUCTS");
      return this.trayiconDetails.optString("parentProductName").equalsIgnoreCase(CommonUtil.getProductName())
         || products.contains(this.trayiconDetails.optString("parentProduct", null));
   }

   public JSONArray getProductDetails(boolean isIntegrated, boolean isNewTrayIcon, boolean isParentHA, boolean isServiceRunning) throws Exception {
      JSONArray products = new JSONArray();
      products.put(StartupUtil.getProductDetails("TAG_NAME"));
      boolean isHAEnabled = Boolean.parseBoolean(StartupUtil.getProductDetails("IS_HA_ENABLED"));
      if (!isParentHA && isIntegrated && isNewTrayIcon && !isServiceRunning && !isHAEnabled) {
         JSONArray jsonArr = new JSONArray(StartupUtil.getProductDetails("INTEGRATED_PRODUCTS"));

         for (int i = 0; i < jsonArr.length(); i++) {
            String productTagName = jsonArr.optString(i, null);
            if (!products.toString().contains(productTagName)) {
               products.put(productTagName);
            }
         }

         JSONArray integProdDispNames = new JSONArray(StartupUtil.getProductDetails("INTEGRATED_PRODUCTS_DISPLAY_NAME", null));
         if (jsonArr.length() == integProdDispNames.length()) {
            for (int ix = 0; ix < jsonArr.length(); ix++) {
               String productTagName = jsonArr.optString(ix, null);
               String productDispName = integProdDispNames.optString(ix, null);
               this.tagVsDispNames.put(productTagName, productDispName);
            }
         }
      }

      return products;
   }

   public void addProductMonitor() throws Exception {
      logger.log(Level.INFO, "Monitoring Products");

      for (int i = 0; i < this.productsRunning.length(); i++) {
         JSONObject json = this.productsRunning.getJSONObject(i);
         if (json.getBoolean("IS_SINGLE_TRAYICON") && !json.getBoolean("IS_HA_ENABLED")
            || json.optString("TAG_NAME").equalsIgnoreCase(StartupUtil.getProductDetails("TAG_NAME"))) {
            logger.log(Level.INFO, "Product Name: " + json.optString("TAG_NAME", null));
            String fileFolder = json.optString("PRODUCT_LOCATION", null) + File.separator + "conf";
            FileAlterationObserver observer = new FileAlterationObserver(fileFolder, new FileFilter() {
               @Override
               public boolean accept(File file) {
                  return file.getName().equalsIgnoreCase("product_detail.conf");
               }
            });
            observer.addListener(new FileAlterationListenerAdaptor() {
               public void onFileChange(File file) {
                  TrayIconHandler.logger.log(Level.INFO, "File Content Changed in " + file);
                  TrayIconHandler.this.executeProgram();
               }

               public void onFileCreate(File file) {
                  TrayIconHandler.logger.log(Level.INFO, "File Created " + file);
                  TrayIconHandler.this.executeProgram();
               }

               public void onFileDelete(File file) {
                  TrayIconHandler.logger.log(Level.INFO, "File Deleted " + file);
                  TrayIconHandler.this.executeProgram();
               }
            });
            this.monitor.addObserver(observer);
         }
      }

      try {
         this.monitor.start();
      } catch (IOException var5) {
         logger.log(Level.INFO, var5.getMessage(), (Throwable)var5);
      } catch (InterruptedException var6) {
         logger.log(Level.INFO, var6.getMessage(), (Throwable)var6);
      } catch (Exception var7) {
         logger.log(Level.INFO, var7.getMessage(), (Throwable)var7);
      }
   }

   public void executeProgram() {
      try {
         boolean isTrayIconChanged = this.monitorProducts();
         this.startAndRun();
         if (isTrayIconChanged) {
            if (this.monitor != null) {
               this.monitor.stop();
            }

            this.monitor = new FileAlterationMonitor(5000L);
            this.addProductMonitor();
         } else {
            logger.log(Level.INFO, "No Change in TrayIcon");
         }

         boolean isHAEnabled = Boolean.parseBoolean(StartupUtil.getProductDetails("IS_HA_ENABLED"));
         if (isHAEnabled && this.trayiconDetails.optString("parentProduct").equalsIgnoreCase(StartupUtil.getProductDetails("TAG_NAME"))) {
            logger.log(Level.INFO, "Starting TrayIcons for Integrated Products that are Running");
            this.startTrayIcons();
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }
   }

   public void startTrayIcons() {
      try {
         JSONArray jsonArr = new JSONArray(StartupUtil.getProductDetails("INTEGRATED_PRODUCTS"));

         for (int i = 0; i < jsonArr.length(); i++) {
            String productTagName = jsonArr.optString(i, null);
            String productLocation = getInstallationLocation(productTagName);
            String urlStr = StartupUtil.getProductURL(productTagName);
            boolean isRunning = false;
            if (urlStr != null) {
               isRunning = ServerHandler.isServerRunning(urlStr);
            }

            if (isRunning) {
               logger.log(Level.INFO, "Starting TrayIcon  " + productTagName);
               TrayIconManager.startTrayIcon(productTagName, this.trayiconDetails.optString("parentProduct", null));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }

   public static void main(String[] args) {
      try {
         if (args.length > 2) {
            Properties trayIconAdditionalParams = new Properties();
            trayIconAdditionalParams.setProperty("trayInfoFileName", args[0]);
            trayIconAdditionalParams.setProperty("processInfoFileName", args[1]);
            trayIconAdditionalParams.setProperty("WebServerPortFileName", args[2]);
            String parentProductNames = StartupUtil.getProductDetails("PARENT_PRODUCT");
            JSONArray parentProducts = new JSONArray(parentProductNames);
            ConfigInfoParser parser = new ConfigInfoParser(trayIconFile);
            JSONObject trayIconDetails = new JSONObject();
            trayIconDetails.put("trayiconBat", parser.getProperty("trayiconBat"));
            trayIconDetails.put("trayiconName", parser.getProperty("trayiconName"));
            trayIconDetails.put("trayiconLibrary", parser.getProperty("trayiconLibrary"));
            String currentProductName = CommonUtil.getProductName();
            boolean isParentProduct = false;
            String productTagName = StartupUtil.getProductDetails("TAG_NAME");
            JSONArray parentProductDetails = new JSONArray();

            for (int i = 0; i < parentProducts.length(); i++) {
               String parentProdTagName = parentProducts.optString(i, null);
               String parentProdName = StartupUtil.getProductName(parentProdTagName);
               parentProdName = parentProdName == null && parentProdTagName.equalsIgnoreCase(productTagName) ? currentProductName : parentProdName;
               if (parentProdName != null && parentProdName.equalsIgnoreCase(currentProductName)) {
                  isParentProduct = true;
               }

               String parentLocation = getInstallationLocation(parentProdTagName);
               boolean isServiceRunning = parentLocation != null ? StartupUtil.isRunningAsService(parentLocation.trim()) : false;
               JSONObject currParentProduct = new JSONObject();
               currParentProduct.put("PRODUCT_NAME", parentProdName).put("TAG_NAME", parentProdTagName).put("IS_SERVICE_RUNNING", isServiceRunning);
               parentProductDetails.put(currParentProduct);
            }

            if (parentProductDetails.length() == 0) {
               String parentLocation = getInstallationLocation(parser.getProperty("parentProduct"));
               boolean isServiceRunning = parentLocation != null ? StartupUtil.isRunningAsService(parentLocation.trim()) : false;
               JSONObject parentProd = new JSONObject();
               parentProd.put("PRODUCT_NAME", parser.getProperty("parentProductName"))
                  .put("TAG_NAME", parser.getProperty("parentProduct"))
                  .put("IS_SERVICE_RUNNING", isServiceRunning);
               parentProductDetails.put(parentProd);
            }

            String isHAEnabled = StartupUtil.getProductDetails("IS_HA_ENABLED");
            if (isHAEnabled != null && isHAEnabled.equalsIgnoreCase("true") || !isParentProduct) {
               String isProductStarted = StartupUtil.getProductDetails("PRODUCT_STATUS");

               while (isProductStarted == null || !isProductStarted.equalsIgnoreCase("STARTED")) {
                  Thread.sleep(5000L);
                  isProductStarted = StartupUtil.getProductDetails("PRODUCT_STATUS");
                  if (!new File(LOCK_FILE).exists()) {
                     logger.log(Level.INFO, "Product is Down. Exiting TrayIcon");
                     System.exit(0);
                  }
               }
            }

            trayIcons = new TrayIconHandler[parentProductDetails.length()];

            for (int i = 0; i < parentProductDetails.length(); i++) {
               JSONObject currParentProduct = parentProductDetails.getJSONObject(i);
               String prodTagName = currParentProduct.optString("TAG_NAME", null);
               String prodName = currParentProduct.optString("PRODUCT_NAME", "");
               boolean isServiceRunning = currParentProduct.optBoolean("IS_SERVICE_RUNNING", false);
               trayIconDetails.put("parentProduct", prodTagName).put("parentProductName", prodName).put("isServiceRunning", isServiceRunning);
               trayIcons[i] = new TrayIconHandler(trayIconAdditionalParams, trayIconDetails);
               trayIcons[i].executeProgram();
            }
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
      }
   }

   public boolean monitorProducts() {
      boolean isParentHA = false;
      boolean isNewTrayIcon = true;
      boolean isIntegrated = false;

      try {
         new JSONObject();
         isIntegrated = this.isProductIntegrated();
         boolean isHAEnabled = Boolean.parseBoolean(StartupUtil.getProductDetails("IS_HA_ENABLED"));
         boolean isChildTrayEnabled = this.trayIconProps.getProperty("alwaysEnable") != null
            ? Boolean.parseBoolean(this.trayIconProps.getProperty("alwaysEnable"))
            : false;
         if (!isChildTrayEnabled
            && !isHAEnabled
            && isIntegrated
            && !CommonUtil.getProductName().equalsIgnoreCase(this.trayiconDetails.optString("parentProductName", null))) {
            String parentLocation = getInstallationLocation(this.trayiconDetails.optString("parentProduct", null));
            if (parentLocation == null) {
               logger.info("Unable to get parent product location using GUID. Trying to get it from Windows Registry");
               parentLocation = RegistryUtil.getInstalledLocationByProductName(this.trayiconDetails.optString("parentProduct", null));
            }

            String parentBinLocation = parentLocation.trim() + File.separator + "bin";
            String batFileLocation = parentBinLocation + this.trayiconDetails.optString("trayiconBat", null);
            if (!new File(batFileLocation).exists()) {
               batFileLocation = parentBinLocation + File.separator + "adsf" + this.trayiconDetails.optString("trayiconBat", null);
            }

            String command = null;
            if (new File(batFileLocation).exists()) {
               logger.log(Level.INFO, "startTrayIcon.bat Location : " + batFileLocation);
               command = "\"" + batFileLocation + "\" \"" + parentBinLocation + "\"";
            } else {
               isNewTrayIcon = false;
               logger.log(Level.INFO, "Not Integrated with Latest Parent Product. Continuing TrayIcon");
            }

            String productDetailsLocation = parentLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
            isParentHA = Boolean.parseBoolean(StartupUtil.getProductDetails("IS_HA_ENABLED", productDetailsLocation));
            if (isParentHA) {
               logger.log(Level.INFO, "Parent Product is HA Enabled. Continuing TrayIcon");
            }

            if (!isParentHA && isNewTrayIcon) {
               boolean isTrayIconRunning = WindowsTrayIcon.isRunning(this.trayiconDetails.optString("trayiconName", null));
               if (isTrayIconRunning) {
                  logger.log(Level.INFO, "Product Integrated. And Parent TrayIcon Already Running. Exiting TrayIcon");
                  this.cleanTray();
                  System.exit(0);
               }

               if (!this.isServiceRunning) {
                  TrayIconManager.process(command);
                  logger.log(Level.INFO, "Product Integrated. Exiting TrayIcon and Starting Parent TrayIcon");
                  this.cleanTray();
                  System.exit(0);
               }
            }
         }

         JSONArray products = this.getProductDetails(isIntegrated, isNewTrayIcon, isParentHA, this.isServiceRunning);
         if (products.length() == 1 || isChildTrayEnabled) {
            isIntegrated = false;
         }

         JSONObject e;
         if (isIntegrated) {
            e = this.getIntegratedProductsStatus(products);
         } else {
            e = this.getCurrentProductStatus(products);
         }

         String status = StartupUtil.getProductDetails("PRODUCT_STATUS");
         if (e.getBoolean("isProductDown") || status != null && status.equalsIgnoreCase("UPDATING")) {
            if (status != null && status.equalsIgnoreCase("UPDATING")) {
               logger.log(Level.INFO, "Product is updating. Exiting TrayIcon ");
            } else if (isIntegrated) {
               logger.log(Level.INFO, "All Products are down. Exiting TrayIcon ");
            } else {
               logger.log(Level.INFO, "Product is down. Exiting TrayIcon ");
            }

            this.cleanTray();
            System.exit(0);
         }

         return e.getBoolean("isProductsChanged");
      } catch (Exception var13) {
         logger.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
         var13.printStackTrace();
         return false;
      }
   }

   public JSONObject getCurrentProductStatus(JSONArray products) throws Exception {
      JSONArray jsonArr = new JSONArray();
      JSONObject productsStatus = new JSONObject();
      this.trayIconItems = 1;
      productsStatus.put("isProductsChanged", false);
      productsStatus.put("isProductDown", true);
      if (products.length() != this.productsRunning.length()) {
         logger.log(Level.INFO, "Starting Non Integrated Product " + CommonUtil.getProductName());
         productsStatus.put("isProductsChanged", true);
      }

      String productTagName = products.optString(0, null);
      String productLocation = getInstallationLocation(productTagName);
      String urlStr = StartupUtil.getProductURL(productTagName);
      boolean isHAEnabled = Boolean.parseBoolean(StartupUtil.getProductDetails("IS_HA_ENABLED"));
      boolean productStatus = "STARTED".equalsIgnoreCase(StartupUtil.getProductDetails("PRODUCT_STATUS"));
      String trayIconBatLocation = productLocation.trim() + File.separator + "bin" + File.separator + this.trayiconDetails.optString("trayiconBat", null);
      String prodDetailFile = productLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
      String productDisplayName = StartupUtil.getProductDetails("DISPLAY_NAME", prodDetailFile);
      if (productDisplayName == null && this.tagVsDispNames.containsKey(productTagName)) {
         productDisplayName = (String)this.tagVsDispNames.get(productTagName);
      }

      productDisplayName = productDisplayName == null ? productTagName : productDisplayName;
      boolean isSingleTrayIcon = new File(trayIconBatLocation).exists();
      boolean isRunning = false;
      if (urlStr != null) {
         isRunning = productStatus && ServerHandler.isServerRunning(urlStr);
      }

      productsStatus.put("isProductDown", !isRunning);
      JSONObject jsonProduct = JSONUtil.getJSONObject(this.productsRunning, "TAG_NAME", productTagName);
      if (jsonProduct != null) {
         if (jsonProduct.getBoolean("IS_RUNNING") != isRunning) {
            productsStatus.put("isProductsChanged", true);
            logger.log(Level.INFO, productTagName + "'s Running Status is " + isRunning);
         }

         if (jsonProduct.getBoolean("IS_SINGLE_TRAYICON") != isSingleTrayIcon) {
            productsStatus.put("isProductsChanged", true);
         }

         if (jsonProduct.getBoolean("IS_HA_ENABLED") != isHAEnabled) {
            productsStatus.put("isProductsChanged", true);
         }
      }

      jsonProduct = new JSONObject();
      jsonProduct.put("TAG_NAME", productTagName);
      jsonProduct.put("DISPLAY_NAME", productDisplayName);
      jsonProduct.put("IS_RUNNING", isRunning);
      jsonProduct.put("PRODUCT_URL", urlStr);
      jsonProduct.put("PRODUCT_LOCATION", productLocation.trim());
      jsonProduct.put("IS_HA_ENABLED", isHAEnabled);
      jsonProduct.put("IS_SINGLE_TRAYICON", isSingleTrayIcon);
      jsonProduct.put("PRODUCT_STATUS", productStatus);
      jsonArr.put(jsonProduct);
      this.productsRunning = jsonArr;
      return productsStatus;
   }

   public JSONObject getIntegratedProductsStatus(JSONArray products) throws Exception {
      JSONObject productsStatus = new JSONObject();
      this.trayIconItems = 1;
      productsStatus.put("isProductsChanged", false);
      productsStatus.put("isProductDown", true);
      if (products.length() != this.productsRunning.length()) {
         if (this.productsRunning.length() == 0) {
            logger.log(Level.INFO, "Starting Parent Product TrayIcon with Integrated Products");
         } else {
            logger.log(Level.INFO, "One or more products has been Integrated/Removed");
         }

         productsStatus.put("isProductsChanged", true);
      }

      JSONArray jsonArr = new JSONArray();

      for (int i = 0; i < products.length(); i++) {
         String productTagName = products.optString(i, null);
         String productLocation = getInstallationLocation(productTagName);
         if (productLocation != null) {
            String urlStr = StartupUtil.getProductURL(productTagName);
            boolean isSingleTrayIcon = false;
            String productBinLocation = productLocation.trim() + File.separator + "bin";
            File trayiconBat = new File(productBinLocation + File.separator + this.trayiconDetails.optString("trayiconBat", null));
            if (!trayiconBat.exists()) {
               trayiconBat = new File(productBinLocation + File.separator + "adsf" + this.trayiconDetails.optString("trayiconBat", null));
            }

            isSingleTrayIcon = trayiconBat.exists() && trayiconBat.length() != 0L;
            boolean isHAEnabled = false;
            String productDetailsLocation = productLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
            isHAEnabled = Boolean.parseBoolean(StartupUtil.getProductDetails("IS_HA_ENABLED", productDetailsLocation));
            if (isSingleTrayIcon && !isHAEnabled && !productTagName.equalsIgnoreCase(StartupUtil.getProductDetails("TAG_NAME", null))) {
               this.trayIconItems++;
            }

            String productDisplayName = StartupUtil.getProductDetails("DISPLAY_NAME", productDetailsLocation);
            if (productDisplayName == null && this.tagVsDispNames.containsKey(productTagName)) {
               productDisplayName = (String)this.tagVsDispNames.get(productTagName);
            }

            productDisplayName = productDisplayName == null ? productTagName : productDisplayName;
            boolean productStatus = "STARTED".equalsIgnoreCase(StartupUtil.getProductDetails("PRODUCT_STATUS", productDetailsLocation));
            boolean isRunning = false;
            if (urlStr != null && isSingleTrayIcon && !isHAEnabled) {
               isRunning = productStatus && ServerHandler.isServerRunning(urlStr);
            }

            productsStatus.put("isProductDown", productsStatus.getBoolean("isProductDown") && !isRunning);
            JSONObject jsonProduct = JSONUtil.getJSONObject(this.productsRunning, "TAG_NAME", productTagName);
            if (jsonProduct != null) {
               if (jsonProduct.getBoolean("IS_RUNNING") != isRunning) {
                  productsStatus.put("isProductsChanged", true);
                  logger.log(Level.INFO, productTagName + "'s Running Status is " + isRunning);
               }

               if (jsonProduct.getBoolean("IS_SINGLE_TRAYICON") != isSingleTrayIcon) {
                  productsStatus.put("isProductsChanged", true);
               }

               if (jsonProduct.getBoolean("IS_HA_ENABLED") != isHAEnabled) {
                  productsStatus.put("isProductsChanged", true);
               }
            }

            jsonProduct = new JSONObject();
            jsonProduct.put("TAG_NAME", productTagName);
            jsonProduct.put("DISPLAY_NAME", productDisplayName);
            jsonProduct.put("IS_RUNNING", isRunning);
            jsonProduct.put("PRODUCT_URL", urlStr);
            jsonProduct.put("IS_SINGLE_TRAYICON", isSingleTrayIcon);
            jsonProduct.put("PRODUCT_LOCATION", productLocation.trim());
            jsonProduct.put("IS_HA_ENABLED", isHAEnabled);
            jsonProduct.put("PRODUCT_STATUS", productStatus);
            jsonArr.put(jsonProduct);
         }
      }

      this.productsRunning = jsonArr;
      return productsStatus;
   }

   public static String getInstallationLocation(String productTagName) {
      String installationLocation = null;

      try {
         if (productInstallationLocationMap.containsKey(productTagName)) {
            installationLocation = productInstallationLocationMap.get(productTagName);
         } else {
            String currProdTagName = StartupUtil.getProductDetails("TAG_NAME");
            if (!productTagName.equalsIgnoreCase(currProdTagName)) {
               String productGUID = StartupUtil.getProductInfoDetails(productTagName, "GUID");
               installationLocation = productGUID != null
                  ? RegistryUtil.getInstalledLocation(productGUID)
                  : RegistryUtil.getInstalledLocationByProductName(StartupUtil.getProductDetails("DISPLAY_NAME"));
            } else {
               installationLocation = new File(System.getProperty("product.home")).getCanonicalPath();
            }

            if (installationLocation != null) {
               productInstallationLocationMap.put(productTagName, installationLocation);
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getInstallationLocation : ", (Throwable)var4);
      }

      return installationLocation;
   }

   public static JSONArray getAllTrayIconProducts() {
      JSONArray allProducts = new JSONArray();
      if (trayIcons != null) {
         for (int i = 0; i < trayIcons.length; i++) {
            if (trayIcons[i] != null) {
               allProducts = JSONUtil.concatJSONArray(allProducts, trayIcons[i].getTrayIconProducts(), new boolean[0]);
            }
         }
      }

      return allProducts;
   }

   public static void setShutdown(boolean flag) throws Exception {
      if (trayIcons != null) {
         for (int i = 0; i < trayIcons.length; i++) {
            if (trayIcons[i] != null) {
               trayIcons[i].setIsShutdown(flag);
            }
         }
      }
   }

   public static void setServerRunningStatus(boolean flag) throws Exception {
      if (trayIcons != null) {
         for (int i = 0; i < trayIcons.length; i++) {
            if (trayIcons[i] != null) {
               trayIcons[i].setRunningServerStatus(flag);
            }
         }
      }
   }

   class TrayIconListner implements ActionListener {
      String runProcess = null;

      @Override
      public void actionPerformed(ActionEvent ae) {
         if (!TrayIconHandler.this.processInProgress) {
            Object obj = ae.getSource();
            if (obj instanceof TrayIconHandler.TrayIconPopupProcessItem) {
               if (Thread.currentThread().getContextClassLoader() == null) {
                  ClassLoader cl = ClassLoader.getSystemClassLoader();
                  Thread.currentThread().setContextClassLoader(cl);
               }

               TrayIconHandler.TrayIconPopupProcessItem menuItem = (TrayIconHandler.TrayIconPopupProcessItem)obj;
               String menuItemName = menuItem.getName();
               this.runProcess = menuItem.getRunProcess();
               TrayIconHandler.logger
                  .log(Level.INFO, "MenuItemName " + menuItemName + " runProcess " + this.runProcess + " product " + menuItem.getProductTagName());
               if (this.runProcess != null) {
                  try {
                     ProcessHandler processHandler = new ProcessHandler(TrayIconHandler.this.processInfoFileName);
                     String productLocation = TrayIconHandler.getInstallationLocation(menuItem.getProductTagName()).trim() + File.separator + "bin";
                     String startupMode = StartupUtil.isRunningAsService(productLocation) ? "service" : "console";
                     ArrayList menus = (ArrayList)TrayIconHandler.this.trayIconProps.get("Menu");
                     String menuId = "";

                     for (Properties trayIconMenuItemMap : menus) {
                        String process = trayIconMenuItemMap.getProperty("RunProcess");
                        if (process.equalsIgnoreCase(this.runProcess)) {
                           menuId = trayIconMenuItemMap.getProperty("Id");
                        }
                     }

                     processHandler.executeProcess(this.runProcess, menuItem.getProductTagName(), productLocation.trim(), startupMode, menuId);
                  } catch (Exception var13) {
                     TrayIconHandler.logger.log(Level.INFO, "Exception while  runProcess " + this.runProcess);
                     var13.printStackTrace();
                  }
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
         if (!TrayIconHandler.this.processInProgress) {
            if (event.getClickCount() == 2 && TrayIconHandler.this.runningServerStatus) {
               String defaultRunProcess = TrayIconHandler.this.trayIconProps.getProperty("DefaultRunProcess");

               try {
                  String productTagName = StartupUtil.getProductDetails("TAG_NAME");
                  String productLocation = TrayIconHandler.getInstallationLocation(productTagName);
                  ProcessHandler processHandler = new ProcessHandler(TrayIconHandler.this.processInfoFileName);
                  processHandler.executeProcess(defaultRunProcess, productTagName, productLocation.trim());
               } catch (Exception var6) {
                  TrayIconHandler.logger.log(Level.INFO, "Exception while  runProcess : " + defaultRunProcess);
                  var6.printStackTrace();
               }
            }
         }
      }

      @Override
      public void mouseReleased(MouseEvent event) {
      }
   }

   class TrayIconPopupProcessItem extends TrayIconPopupSimpleItem {
      private String productDisplayName;
      private String productTagName;
      private Class invokeClass;
      private String runProcess;

      TrayIconPopupProcessItem(String s) {
         super(s);
      }

      public String getRunProcess() {
         return this.runProcess;
      }

      public String getProductDisplayName() {
         return this.productDisplayName;
      }

      public String getProductTagName() {
         return this.productTagName;
      }

      public Class getInvokeClass() {
         return this.invokeClass;
      }

      public void setRunProcess(String runProcess) {
         this.runProcess = runProcess;
      }

      public void setProductDisplayName(String productDisplayName) {
         this.productDisplayName = productDisplayName;
      }

      public void setProductTagName(String productTagName) {
         this.productTagName = productTagName;
      }

      public void setInvokeClass(Class invokeClass) {
         this.invokeClass = invokeClass;
      }
   }
}
