package com.adventnet.tools.prevalent;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Properties;

public final class Validation {
   private static Validation valid = null;
   private int type;
   private boolean copyLicense = true;
   private String newtype = null;
   private String category = null;
   private String companyName = null;
   private String userName = null;
   private String productName = null;
   private String productVersion = null;
   private boolean rtuser = false;
   private String invalidFile = "Invalid License File";
   private String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";
   private ArrayList components = null;
   private final int NEWLICENSE = 0;
   private final int OLDLICENSE = 1;
   private int LICENSETYPE = -1;
   private Date expiryDate = null;
   private boolean register = false;
   private boolean fnf = false;
   private boolean invalid = false;
   private boolean invalidUser = false;
   private String userType = null;

   private Validation() {
   }

   public static Validation getInstance() {
      if (valid == null) {
         valid = new Validation();
      }

      return valid;
   }

   public void reInitialize() {
      if (valid != null) {
         valid = null;
      }
   }

   public void validate(String lFilePath, boolean mode) {
      this.rtuser = false;
      File lFile = this.getXFile(lFilePath, "AdventNetLicense.xml");
      if (this.getXFile(lFilePath, "AdventNetLicense.xml").exists()) {
         lFile = this.getXFile(lFilePath, "AdventNetLicense.xml");
         String licenseFile = lFile.toString();
         Vendee client = Vendee.getInstance();
         client.setMode(mode);
         if (lFile.exists()) {
            if (this.validateFile(licenseFile, mode)) {
               this.rtuser = true;
            }
         } else if (client.readFile()) {
            this.setProductName(client.getProductName());
            this.setProductVersion(client.getProductVersion());
            this.setUserName(client.getUserName());
            this.setCompanyName(client.getCompanyName());
            this.setUserType(client.getUserType());
            this.LICENSETYPE = 1;
            this.rtuser = true;
         } else {
            this.showError("ERROR CODE : 505", mode, 505);
         }
      }
   }

   public boolean doValidation(String lFilePath, String userName, String filePath, boolean mode) {
      return this.doValidation(lFilePath, userName, filePath, mode, true);
   }

   public boolean doValidation(String lFilePath, String userName, String filePath, boolean mode, boolean diplayEvalPeriod) {
      this.LICENSETYPE = 0;
      String licenseFile = null;
      File file = new File(filePath);
      if (!file.isAbsolute()) {
         licenseFile = file.getAbsolutePath();
      } else {
         licenseFile = filePath;
      }

      if (!file.exists()) {
         this.setFNFError();
         this.showError("ERROR CODE : 506", mode, 506);
         return false;
      } else {
         InputFileParser parser = null;

         try {
            parser = new InputFileParser(licenseFile);
         } catch (Exception var61) {
            this.setInvalidFileError();
            this.showError("ERROR CODE : 507", mode, 507);
            return false;
         }

         DataClass data = parser.getDataClass();
         ArrayList users = data.getUsers();
         ArrayList licensee = data.getDetails();
         User user = data.getUserObject(userName);
         if (user == null) {
            this.setInvalidUserError();
            this.showError("ERROR CODE : 508", mode, 508);
            return false;
         } else {
            this.setUserName(userName);
            String type = user.getLicenseType();
            String company = user.getCompanyName();
            this.setCompanyName(company);
            String mailID = user.getMailId();
            String evalDays = user.getNumberOfDays();
            String macID = user.getMacId();
            String expiryDate = user.getExpiryDate();
            String key = user.getKey();
            String wholeKey = data.getLicenseFileKey();
            ArrayList ID = user.getIDs();

            try {
               this.copyLicense = true;
               Indication indicate = Indication.getInstance();
               indicate.deSerialize();
               int map = indicate.getProductName();
               indicate.productNameDeSerialize();
               int prod = indicate.getProductNameInt();
               boolean isNative = indicate.isNativeFilesToBeBundled();
               boolean isTrialMacBased = indicate.isTrialMacBased();
               boolean mandatoryMacBased = indicate.mandatoryMacLicense();
               String regCheck = indicate.getTheRegCheck();
               if (map != prod) {
                  this.showError("ERROR CODE : 509", mode, 507);
                  return false;
               }

               String encodedKey = Encode.getFinalKey(data.getWholeKeyBuffer());
               if (!encodedKey.equals(wholeKey)) {
                  this.setInvalidFileError();
                  this.showError("ERROR CODE : 488", mode, 488);
                  return false;
               }

               String productVersion = indicate.getProductVersion();
               this.setProductVersion(productVersion);
               int idSize = ID.size();

               for (int j = 0; j < idSize; j++) {
                  String mapID = (String)ID.get(j);
                  Details details = data.getDetails(mapID);
                  if (details == null) {
                     this.showError("ERROR CODE : 510", mode, 510);
                     return false;
                  }

                  String prd = details.getProductName();
                  String ver = details.getProductVersion();
                  String prdLType = details.getProductLicenseType();
                  String category = details.getProductCategory();
                  this.setProductName(prd);
                  this.setComponents(details.getComponents());
                  this.setType(prdLType);
                  this.setCategory(category);
                  if (prd == null || ver == null) {
                     this.showError("ERROR CODE : 511", mode, 511);
                     return false;
                  }

                  int iamValidation = this.meIamValidation(details.isComponentPresent("meiam"));
                  if (iamValidation > 0) {
                     this.showError("ERROR CODE : " + iamValidation, mode, iamValidation);
                     return false;
                  }

                  int value = Laterality.getMapValue(prd);
                  if (value == -1) {
                     value = Laterality.getHashCode(prd);
                  }

                  if (map == value || type.equals("AddOn")) {
                     String returnKey = Encode.getKey(userName, company, mailID, macID, expiryDate, evalDays, type, null, null, null, null);
                     if (key.equals(returnKey)) {
                        Vendee client = Vendee.getInstance();
                        client.setMode(mode);
                        String machineMac = null;
                        if (isNative || isTrialMacBased) {
                           if (user.getMacId() != null && !user.getMacId().equalsIgnoreCase("NO")) {
                              machineMac = client.getTheMacID(user.getMacId());
                           } else {
                              machineMac = "NO";
                           }
                        }

                        String regProduct = new Integer(map).toString();
                        ROperation operation = ROperation.getInstance();
                        String regisKey = operation.getRegValues(regProduct, productVersion);
                        int index = regisKey.lastIndexOf("-");
                        String registryKey;
                        if (index != -1) {
                           registryKey = regisKey.substring(0, index);
                        } else {
                           registryKey = regisKey;
                        }

                        Calendar cal = Calendar.getInstance();
                        Date currentDate = LUtil.getCurrentDate(cal);
                        String registryDate = "";
                        if (index != -1) {
                           registryDate = regisKey.substring(index + 1);
                        }

                        Date regTmpDate = null;
                        if (!registryDate.equals("")) {
                           regTmpDate = LUtil.getTheDate(registryDate, true);
                        }

                        int check = -1;
                        if (regTmpDate != null) {
                           check = client.compareTo(regTmpDate, currentDate);
                        }

                        if (type.equals("Free")) {
                           this.setUserType("F");
                           this.setUserName("Evaluation User");
                           boolean cust = client.first(userName, company, key, "0", expiryDate, "F", wholeKey);
                           if (cust) {
                              this.rtuser = true;
                              return true;
                           }

                           return false;
                        }

                        if (type.equals("AddOn")) {
                           this.copyLicense = false;
                           String licenseFileCheck = lFilePath + File.separator + LUtil.getLicenseDir() + File.separator + "AdventNetLicense.xml";
                           if (!new File(licenseFileCheck).exists()) {
                              licenseFileCheck = lFilePath + File.separator + LUtil.getLicenseDir() + File.separator + "StandardEvaluation.xml";
                           }

                           Validity val = new Validity(licenseFileCheck);
                           boolean bool = val.process();
                           if (bool) {
                              AddOn add = AddOn.getInstance();
                              add.updateXML(this.components, lFilePath, mapID);
                              this.validate(lFilePath, mode);
                              return true;
                           }

                           this.showError("ERROR CODE : 547", mode, 547);
                           return false;
                        }

                        if (type.equals("Evaluation")) {
                           if (Indication.getInstance().getFirstTimeUser()) {
                              if (!Wield.getInstance().getUserType().equals("T") || Wield.getInstance().getEvaluationDays() <= 0L) {
                                 String ls = ToolsUtils.getString("Invalid license");
                                 if (mode) {
                                    LUtil.showError("", ls, this.contactMesg, "Information", -5);
                                 } else {
                                    LUtil.showCMDError("", ls, this.contactMesg, -6);
                                 }

                                 return false;
                              }

                              evalDays = Long.toString(Wield.getInstance().getEvaluationDays() + 1L);
                           }

                           boolean oneTime = false;
                           Indication util = Indication.getInstance();
                           util.deSerialize();
                           oneTime = util.oneTimeStandardEval();
                           this.setUserType("T");
                           ArrayList macArray = this.getTheMacIDList(macID);
                           if (!macArray.contains(machineMac) && machineMac != null) {
                              this.showError("ERROR CODE : 546", mode, 546);
                              return false;
                           }

                           if (!registryKey.equals(key) || check <= 0 && !oneTime) {
                              boolean cust = client.first(userName, company, key, evalDays, expiryDate, "T", wholeKey);
                              if (cust) {
                                 String lastAccessDate = client.getTheLastAccessedDate();
                                 String lastDate = "-" + lastAccessDate.replace(' ', ':');
                                 boolean bb = operation.writeRegValue(regProduct, productVersion, key + lastDate);
                                 this.setExpiryDate(client.getEvaluationExpiryDate());
                                 this.rtuser = true;
                                 return true;
                              }

                              return false;
                           }

                           this.showError("ERROR CODE : 504", mode, 504);
                           return false;
                        }

                        if (type.equals("Registered")) {
                           this.setUserType("R");
                           if (!mandatoryMacBased || macID != null && !macID.equals("NO")) {
                              ArrayList macArrayx = this.getTheMacIDList(macID);
                              if (!macArrayx.contains(machineMac) && machineMac != null) {
                                 this.showError("ERROR CODE : 503", mode, 503);
                                 return false;
                              }

                              if (evalDays != null || expiryDate != null && !expiryDate.equals("never")) {
                                 if (registryKey.equals(key) && check > 0) {
                                    return false;
                                 }

                                 boolean cust = client.first(userName, company, key, evalDays, expiryDate, "R", wholeKey);
                                 if (cust) {
                                    this.setExpiryDate(client.getEvaluationExpiryDate());
                                    String lastAccessDate = client.getTheLastAccessedDate();
                                    String lastDate = "-" + lastAccessDate.replace(' ', ':');
                                    operation.writeRegValue(regProduct, productVersion, key + lastDate);
                                    this.rtuser = true;
                                    return true;
                                 }

                                 return false;
                              }

                              client.getRegisterState(userName, company, key, wholeKey);
                              this.rtuser = true;
                              return true;
                           }

                           this.showError("ERROR CODE : 1000", mode, 1000);
                           return false;
                        }
                     }
                  }
               }
            } catch (Exception var62) {
               var62.printStackTrace();
               this.showError("ERROR CODE : 501", mode, 501);
               return false;
            }

            this.showError("ERROR CODE : 500", mode, 500);
            return false;
         }
      }
   }

   public boolean doOldValidation(String userName, String companyName, String email, String userType, String key, boolean display) {
      this.LICENSETYPE = 1;
      this.setUserName(userName);
      this.setCompanyName(companyName);
      this.setUserType(userType);
      Formalize form = Formalize.getInstance();
      if (userType.equals("R")) {
         this.rtuser = form.doFormalize(userName, companyName, email, userType, key, display);
      }

      if (key.length() == 24) {
         this.setType(form.getType(key));
      } else if (key.length() == 20) {
         this.setType(form.getOldLType());
      }

      this.setProductName(form.getProductName());
      this.setProductVersion(form.getProductVersion());
      if (this.rtuser) {
         File licenseFile = new File(LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "AdventNetLicense.xml");
         if (licenseFile.exists()) {
            licenseFile.delete();
         }
      }

      return this.rtuser;
   }

   private void setComponents(ArrayList vector) {
      this.components = vector;
   }

   private void setType(int i) {
      this.type = i;
   }

   private void setType(String i) {
      this.newtype = i;
   }

   private void setCategory(String cat) {
      this.category = cat;
   }

   private void setUserName(String user) {
      this.userName = user;
   }

   public String getCompanyName() {
      if (this.LICENSETYPE == 0) {
         try {
            Indication util = Indication.getInstance();
            util.deSerialize();
            this.companyName = util.getTheCompanyName();
            return this.companyName;
         } catch (Exception var2) {
            return null;
         }
      } else {
         return this.LICENSETYPE == 1 ? this.companyName : null;
      }
   }

   public String getUserName() {
      if (this.LICENSETYPE == 0) {
         try {
            Indication util = Indication.getInstance();
            util.deSerialize();
            this.userName = util.getTheUserName();
            return this.userName;
         } catch (Exception var2) {
            return null;
         }
      } else {
         return this.LICENSETYPE == 1 ? this.userName : null;
      }
   }

   public String getEvaluationExpiryDate() {
      if (this.LICENSETYPE != 0 && this.LICENSETYPE != 1) {
         return null;
      } else {
         try {
            Indication util = Indication.getInstance();
            util.deSerialize();
            return util.getEvalExpiryDate();
         } catch (Exception var2) {
            return null;
         }
      }
   }

   private void setCompanyName(String name) {
      this.companyName = name;
   }

   private void setProductName(String name) {
      this.productName = name;
   }

   public String getProductName() {
      if (this.LICENSETYPE == 0) {
         return this.productName;
      } else {
         return this.LICENSETYPE == 1 ? this.productName : null;
      }
   }

   private void setProductVersion(String name) {
      this.productVersion = name;
   }

   public long getEvaluationDays() {
      return this.expiryDate != null ? this.getDays(this.expiryDate) : 0L;
   }

   public String getProductVersion() {
      if (this.LICENSETYPE == 0) {
         try {
            Indication util = Indication.getInstance();
            util.deSerialize();
            this.productVersion = util.getProductVersion();
            return this.productVersion;
         } catch (Exception var2) {
            return null;
         }
      } else {
         return this.LICENSETYPE == 1 ? this.productVersion : null;
      }
   }

   public int getType() {
      if (this.LICENSETYPE == 0) {
         return this.newtype == null ? -1 : LUtil.getNewType(this.newtype);
      } else if (this.LICENSETYPE != 1) {
         return -1;
      } else {
         try {
            Formalize form = Formalize.getInstance();
            Indication util = Indication.getInstance();
            util.deSerialize();
            String key = util.getTheKey();
            if (key != null && key.length() == 24) {
               this.type = form.getType(key);
            } else if (key != null && key.length() == 20) {
               this.type = form.getOldLType();
            }

            this.productVersion = form.getProductVersion();
         } catch (Exception var4) {
         }

         Product suppProd = this.getSupportedProduct(this.productVersion, LUtil.getMapping(this.type));
         if (suppProd == null) {
            return -1;
         } else {
            String stype = new String(Encode.revShiftBytes(suppProd.getProductLicenseType()));
            return LUtil.getNewType(stype);
         }
      }
   }

   public String getTypeString() {
      if (this.LICENSETYPE == 0) {
         return this.newtype == null ? null : this.newtype;
      } else if (this.LICENSETYPE != 1) {
         return null;
      } else {
         try {
            Formalize form = Formalize.getInstance();
            Indication util = Indication.getInstance();
            util.deSerialize();
            String key = util.getTheKey();
            if (key != null && key.length() == 24) {
               this.type = form.getType(key);
            } else if (key != null && key.length() == 20) {
               this.type = form.getOldLType();
            }

            this.productVersion = form.getProductVersion();
         } catch (Exception var4) {
         }

         Product suppProd = this.getSupportedProduct(this.productVersion, LUtil.getMapping(this.type));
         return suppProd == null ? null : new String(Encode.revShiftBytes(suppProd.getProductLicenseType()));
      }
   }

   private Product getSupportedProduct(String version, String type) {
      BObject bobject = null;

      try {
         Indication indication = Indication.getInstance();
         indication.productNameDeSerialize();
         bobject = indication.getBCObject();
         return bobject.getSupportedProduct(version, type);
      } catch (Exception var5) {
         var5.printStackTrace();
         return null;
      }
   }

   public int getProductCategory() {
      if (this.LICENSETYPE == 0) {
         return this.category == null ? -1 : LUtil.getNewCategory(this.category);
      } else if (this.LICENSETYPE != 1) {
         return -1;
      } else {
         try {
            Formalize form = Formalize.getInstance();
            Indication util = Indication.getInstance();
            util.deSerialize();
            String key = util.getTheKey();
            if (key != null && key.length() == 24) {
               this.type = form.getType(key);
            } else if (key != null && key.length() == 20) {
               this.type = form.getOldLType();
            }

            this.productVersion = form.getProductVersion();
         } catch (Exception var4) {
         }

         Product suppProd = this.getSupportedProduct(this.productVersion, LUtil.getMapping(this.type));
         if (suppProd == null) {
            return -1;
         } else {
            String stype = new String(Encode.revShiftBytes(suppProd.getProductCategory()));
            return LUtil.getNewCategory(stype);
         }
      }
   }

   public String getProductCategoryString() {
      if (this.LICENSETYPE == 0) {
         return this.category == null ? null : this.category;
      } else if (this.LICENSETYPE != 1) {
         return null;
      } else {
         try {
            Formalize form = Formalize.getInstance();
            Indication util = Indication.getInstance();
            util.deSerialize();
            String key = util.getTheKey();
            if (key != null && key.length() == 24) {
               this.type = form.getType(key);
            } else if (key != null && key.length() == 20) {
               this.type = form.getOldLType();
            }

            this.productVersion = form.getProductVersion();
         } catch (Exception var4) {
         }

         Product suppProd = this.getSupportedProduct(this.productVersion, LUtil.getMapping(this.type));
         return suppProd == null ? null : new String(Encode.revShiftBytes(suppProd.getProductCategory()));
      }
   }

   public boolean copyLicenseFile(String filePath, String file) {
      try {
         if (!this.copyLicense) {
            return true;
         }

         String licenseFile = null;
         File lfile = new File(file);
         if (!lfile.isAbsolute()) {
            licenseFile = lfile.getAbsolutePath();
         } else {
            licenseFile = file;
         }

         if (lfile.exists()) {
            FileInputStream input = new FileInputStream(licenseFile);
            String dest = null;
            if (LUtil.getLicenseDir().equals(".")) {
               dest = filePath + File.separator + "AdventNetLicense.xml";
            } else {
               dest = filePath + File.separator + LUtil.getLicenseDir() + File.separator + "AdventNetLicense.xml";
            }

            File ff = new File(dest);
            this.createParentDirsIfNeeded(ff);
            if (new File(licenseFile).compareTo(ff) != 0) {
               this.writeFile(input, dest);
            }

            return true;
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return false;
   }

   private boolean createParentDirsIfNeeded(File fileArg) {
      File parentFile = fileArg.getParentFile();
      return parentFile.exists() ? true : parentFile.mkdirs();
   }

   private void writeFile(InputStream unzipper, String path) {
      try {
         int BUFFER = 10240;
         byte[] data = new byte[10240];
         FileOutputStream out = new FileOutputStream(path);
         BufferedInputStream origin = new BufferedInputStream(unzipper, 10240);

         int count;
         while ((count = origin.read(data, 0, 10240)) != -1) {
            out.write(data, 0, count);
         }

         out.flush();
         out.close();
         origin.close();
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public boolean isVRTUser() {
      return this.rtuser;
   }

   public String getUserInfoJson() {
      StringBuffer retBuff = new StringBuffer();
      retBuff.append("{\"company\":\"" + this.getCompanyName() + "\",");
      retBuff.append("\"expirydays\":\"" + this.getEvaluationDays() + "\",");
      retBuff.append("\"expirydate\":\"" + this.getEvaluationExpiryDate() + "\",");
      retBuff.append("\"edition_type\":\"" + this.getTypeString() + "\",");
      retBuff.append("\"edition_category\":\"" + this.getProductCategoryString() + "\",");
      retBuff.append("\"product\":\"" + this.getProductName() + "\",");
      retBuff.append("\"version\":\"" + this.getProductVersion() + "\",");
      retBuff.append("\"name\":\"" + this.getUserName() + "\",");
      retBuff.append("\"usertype\":\"" + this.getUserType() + "\"}");
      return retBuff.toString();
   }

   public String getAllModulesAsJson(boolean includeOnlyLicenseModules) {
      StringBuffer retBuff = null;
      if (this.components != null) {
         retBuff = new StringBuffer();

         for (Object compObj : this.components) {
            Component comp = (Component)compObj;
            if (!includeOnlyLicenseModules || !comp.getName().equals("AMS") || !comp.getName().equals("LicenseDetails")) {
               StringBuffer moduleBuffer = new StringBuffer();
               ArrayList list = comp.getProperties();
               if (list.size() > 0) {
                  for (int i = 0; i < list.size(); i += 2) {
                     moduleBuffer.append("\"" + list.get(i) + "\":\"" + list.get(i + 1) + "\",");
                  }
               } else {
                  moduleBuffer.append("\"" + comp.getName() + "\":\"" + comp.getName() + "\",");
               }

               retBuff.append("\"" + comp.getName() + "\":{" + moduleBuffer.toString().substring(0, moduleBuffer.length() - 1) + "},");
            }
         }
      }

      return "{" + retBuff.toString().substring(0, retBuff.length() - 1) + "}";
   }

   public ArrayList<HashMap<String, Properties>> getAllModuleProperties(boolean includeOnlyLicenseModules) {
      ArrayList<HashMap<String, Properties>> allModules = null;
      if (this.components != null) {
         allModules = new ArrayList<>();

         for (Object compObj : this.components) {
            Component comp = (Component)compObj;
            System.out.println("comp ---- " + comp.getName());
            if (!includeOnlyLicenseModules || !comp.getName().equals("AMS") || !comp.getName().equals("LicenseDetails")) {
               HashMap<String, Properties> map = new HashMap<>();
               Properties prop = new Properties();
               ArrayList list = comp.getProperties();
               if (list.size() > 0) {
                  for (int i = 0; i < list.size(); i += 2) {
                     prop.put(list.get(i), list.get(i + 1));
                  }
               } else {
                  prop.put(comp.getName(), comp.getName());
               }

               map.put(comp.getName(), prop);
               allModules.add(map);
            }
         }
      }

      return allModules;
   }

   public Properties getModuleProperties(String moduleName) {
      if (this.LICENSETYPE == 0) {
         if (this.components == null) {
            return null;
         } else {
            int size = this.components.size();

            for (int i = 0; i < size; i++) {
               Component comp = (Component)this.components.get(i);
               String name = comp.getName();
               if (name.equals(moduleName)) {
                  Properties prop = new Properties();
                  ArrayList list = comp.getProperties();
                  int count = list.size();

                  for (int j = 0; j < count; j += 2) {
                     Object key = list.get(j);
                     Object value = list.get(j + 1);
                     prop.put(key, value);
                  }

                  return prop;
               }
            }

            return null;
         }
      } else if (this.LICENSETYPE != 1) {
         return null;
      } else {
         try {
            Formalize form = Formalize.getInstance();
            Indication util = Indication.getInstance();
            util.deSerialize();
            String key = util.getTheKey();
            if (key != null && key.length() == 24) {
               this.type = form.getType(key);
            } else if (key != null && key.length() == 20) {
               this.type = form.getOldLType();
            }

            this.productVersion = form.getProductVersion();
         } catch (Exception var14) {
         }

         Product suppProd = this.getSupportedProduct(this.productVersion, LUtil.getMapping(this.type));
         if (suppProd == null) {
            return null;
         } else {
            ArrayList components = suppProd.getComponents();
            if (components == null) {
               return null;
            } else {
               int size = components.size();

               for (int ix = 0; ix < size; ix++) {
                  Component comp = (Component)components.get(ix);
                  String name = comp.getName();
                  if (name.equals(Encode.swap(moduleName))) {
                     Properties prop = new Properties();
                     ArrayList list = comp.getProperties();
                     int count = list.size();

                     for (int j = 0; j < count; j += 2) {
                        Object key = list.get(j);
                        Object value = list.get(j + 1);
                        prop.put(key, value);
                     }

                     return prop;
                  }
               }

               return null;
            }
         }
      }
   }

   public ArrayList getAllModules() {
      if (this.LICENSETYPE != 0) {
         return null;
      } else {
         ArrayList compList = new ArrayList();
         int size = this.components.size();

         for (int i = 0; i < size; i++) {
            Component comp = (Component)this.components.get(i);
            compList.add(comp.getName());
         }

         return compList;
      }
   }

   public boolean isModulePresent(String moduleName) {
      if (this.LICENSETYPE == 0) {
         if (this.components != null) {
            int size = this.components.size();

            for (int i = 0; i < size; i++) {
               Component comp = (Component)this.components.get(i);
               String name = comp.getName();
               if (name.equals(moduleName)) {
                  return true;
               }
            }

            return false;
         } else {
            return false;
         }
      } else if (this.LICENSETYPE != 1) {
         return false;
      } else {
         try {
            Formalize form = Formalize.getInstance();
            Indication util = Indication.getInstance();
            util.deSerialize();
            String key = util.getTheKey();
            if (key != null && key.length() == 24) {
               this.type = form.getType(key);
            } else if (key != null && key.length() == 20) {
               this.type = form.getOldLType();
            }

            this.productVersion = form.getProductVersion();
         } catch (Exception var8) {
         }

         Product suppProd = this.getSupportedProduct(this.productVersion, LUtil.getMapping(this.type));
         if (suppProd == null) {
            return false;
         } else {
            ArrayList components = suppProd.getComponents();
            if (components != null) {
               int size = components.size();

               for (int ix = 0; ix < size; ix++) {
                  Component comp = (Component)components.get(ix);
                  String name = comp.getName();
                  if (name.equals(Encode.swap(moduleName))) {
                     return true;
                  }
               }

               return false;
            } else {
               return false;
            }
         }
      }
   }

   private boolean validateFile(String licenseFile, boolean mode) {
      this.LICENSETYPE = 0;
      Indication indicate = null;

      try {
         indicate = Indication.getInstance();
         indicate.deSerialize();
         indicate.productNameDeSerialize();
      } catch (Exception var51) {
         this.showError("ERROR CODE : 499", mode, 499);
         return false;
      }

      int map = indicate.getProductName();
      int prod = indicate.getProductNameInt();
      boolean isNative = indicate.isNativeFilesToBeBundled();
      boolean isTrialMacBased = indicate.isTrialMacBased();
      boolean mandatoryMacBased = indicate.mandatoryMacLicense();
      String userName = indicate.getTheUserName();
      String regCheck = indicate.getTheRegCheck();
      String lastAccessedString = indicate.getLastAccessedDate();
      String fileKey = indicate.getFileKey();
      if (map != prod) {
         this.showError("ERROR CODE : 498", mode, 498);
         return false;
      } else {
         InputFileParser parser = null;

         try {
            parser = new InputFileParser(licenseFile);
         } catch (Exception var50) {
            this.showError("ERROR CODE : 497", mode, 497);
            return false;
         }

         DataClass data = parser.getDataClass();
         ArrayList users = data.getUsers();
         ArrayList licensee = data.getDetails();
         User user = data.getUserObject(userName);
         String wholeKey = data.getLicenseFileKey();
         String encodedKey = Encode.getFinalKey(data.getWholeKeyBuffer());
         if (!encodedKey.equals(wholeKey)) {
            this.setInvalidFileError();
            this.showError("ERROR CODE : 488", mode, 488);
            return false;
         } else if (user == null) {
            this.showError("ERROR CODE : 496", mode, 496);
            return false;
         } else {
            this.setUserName(userName);
            String type = user.getLicenseType();
            String company = user.getCompanyName();
            this.setCompanyName(company);
            String mailID = user.getMailId();
            String evalDays = user.getNumberOfDays();
            String macID = user.getMacId();
            String expiryDate = user.getExpiryDate();
            String key = user.getKey();
            ArrayList ID = user.getIDs();

            try {
               String productVersion = indicate.getProductVersion();
               this.setProductVersion(productVersion);
               int idSize = ID.size();

               for (int j = 0; j < idSize; j++) {
                  String mapID = (String)ID.get(j);
                  Details details = data.getDetails(mapID);
                  if (details == null) {
                     this.showError("ERROR CODE : 495", mode, 495);
                     return false;
                  }

                  String prd = details.getProductName();
                  String ver = details.getProductVersion();
                  String prdLType = details.getProductLicenseType();
                  String category = details.getProductCategory();
                  this.setProductName(prd);
                  this.setComponents(details.getComponents());
                  this.setType(prdLType);
                  this.setCategory(category);
                  if (prd == null || ver == null) {
                     this.showError("ERROR CODE : 494", mode, 494);
                     return false;
                  }

                  int iamValidation = this.meIamValidation(details.isComponentPresent("meiam"));
                  if (iamValidation > 0) {
                     this.showError("ERROR CODE : " + iamValidation, mode, iamValidation);
                     return false;
                  }

                  int value = Laterality.getMapValue(prd);
                  if (value == -1) {
                     value = Laterality.getHashCode(prd);
                  }

                  if (map == value) {
                     String returnKey = Encode.getKey(userName, company, mailID, macID, expiryDate, evalDays, type, null, null, null, null);
                     if (key.equals(returnKey)) {
                        Vendee client = Vendee.getInstance();
                        client.setMode(mode);
                        String machineMac = null;
                        if (isNative || isTrialMacBased) {
                           if (user.getMacId() != null && !user.getMacId().equalsIgnoreCase("NO")) {
                              machineMac = client.getTheMacID(user.getMacId());
                           } else {
                              machineMac = "NO";
                           }
                        }

                        String regProduct = new Integer(map).toString();
                        ROperation operation = ROperation.getInstance();
                        String regisKey = operation.getRegValues(regProduct, productVersion);
                        int index = regisKey.lastIndexOf("-");
                        if (index != -1) {
                           String registryKey = regisKey.substring(0, index);
                        }

                        String dateKey = "";
                        if (regCheck.equals("T")) {
                           dateKey = "-" + lastAccessedString.replace(' ', ':');
                           boolean registryboolean = false;
                           registryboolean = operation.writeRegValue(regProduct, productVersion, key + dateKey);
                        }

                        if (type.equals("Free")) {
                           this.setUserType("F");
                           this.rtuser = true;
                           return true;
                        }

                        if (type.equals("Evaluation")) {
                           this.setUserType("T");
                           ArrayList macArray = this.getTheMacIDList(macID);
                           if (!macArray.contains(machineMac) && macID != null && machineMac != null) {
                              this.showError("ERROR CODE : 546", mode, 546);
                              return false;
                           }

                           boolean cust = client.getClienteleState();
                           this.register = client.getRegister();
                           if (cust) {
                              this.setExpiryDate(client.getEvaluationExpiryDate());
                              this.rtuser = true;
                              return true;
                           }

                           return false;
                        }

                        if (type.equals("Registered")) {
                           this.setUserType("R");
                           ArrayList macArrayx = this.getTheMacIDList(macID);
                           if (!mandatoryMacBased || macID != null && !macID.equals("NO")) {
                              if (!macArrayx.contains(machineMac) && machineMac != null) {
                                 this.showError("ERROR CODE : 492", mode, 492);
                                 return false;
                              }

                              if (evalDays != null || expiryDate != null && !expiryDate.equals("never")) {
                                 boolean cust = client.getClienteleState();
                                 this.register = client.getRegister();
                                 if (cust) {
                                    this.setExpiryDate(client.getEvaluationExpiryDate());
                                    this.rtuser = true;
                                    return true;
                                 }

                                 return false;
                              }

                              client.getRegisterState(userName, company, key, fileKey);
                              this.rtuser = true;
                              return true;
                           }

                           this.showError("ERROR CODE : 1000", mode, 1000);
                           return false;
                        }
                     }
                  }
               }
            } catch (Exception var52) {
               this.showError("ERROR CODE : 490", mode, 490);
               return false;
            }

            this.showError("ERROR CODE : 489", mode, 489);
            return false;
         }
      }
   }

   private void setExpiryDate(Date date) {
      this.expiryDate = date;
   }

   private long getDays(Date d) {
      long expirytimeinmillis = d.getTime();
      Date currentdate = new Date();
      long currenttimeinmillis = currentdate.getTime();
      long difference = expirytimeinmillis - currenttimeinmillis;
      return difference / 86400000L;
   }

   public boolean getRegister() {
      return this.register;
   }

   public void setUserType(String type) {
      this.userType = type;
   }

   public String getUserType() {
      return this.userType;
   }

   private void showError(String code, boolean mode, int codeInt) {
      if (this.fnf) {
         this.invalidFile = "The license file is not present in the specified location.";
      }

      if (this.invalid) {
         this.invalidFile = "The license file specified is not valid.";
      }

      if (this.invalidUser) {
         this.invalidFile = "The User Name entered is not present in the license file.";
      }

      if (mode) {
         LUtil.showError(code, this.invalidFile, this.contactMesg, "Error", codeInt);
      } else {
         LUtil.showCMDError(code, this.invalidFile, this.contactMesg, codeInt);
      }
   }

   private boolean setFNFError() {
      this.fnf = true;
      return this.fnf;
   }

   private boolean setInvalidFileError() {
      this.invalid = true;
      return this.invalid;
   }

   private boolean setInvalidUserError() {
      this.invalidUser = true;
      return this.invalidUser;
   }

   public boolean isRegisteredFile(String filePath, String userName, boolean mode) {
      String licenseFile = null;
      File file = new File(filePath);
      if (!file.isAbsolute()) {
         licenseFile = file.getAbsolutePath();
      } else {
         licenseFile = filePath;
      }

      if (!file.exists()) {
         this.showError("ERROR CODE : 474", mode, 474);
         return false;
      } else {
         InputFileParser parser = null;

         try {
            parser = new InputFileParser(licenseFile);
         } catch (Exception var11) {
            this.showError("ERROR CODE : 473", mode, 473);
            return false;
         }

         DataClass data = parser.getDataClass();
         ArrayList users = data.getUsers();
         User user = data.getUserObject(userName);
         if (user == null) {
            this.showError("ERROR CODE : 472", mode, 472);
            return false;
         } else {
            String type = user.getLicenseType();
            return true;
         }
      }
   }

   private ArrayList getTheMacIDList(String id) {
      ArrayList macArray = new ArrayList(2);
      macArray.add("NO");
      if (id == null) {
         return macArray;
      } else {
         if (!id.equals("NULL") || !id.equals("null")) {
            macArray.add(id);
            macArray.add("aldqQQNd");
            macArray.add("aldqQRGq");
            macArray.add("aldqQRCb");
            macArray.add("aldqQJSw");
            macArray.add("aadEXLmk");
            macArray.add("aacQJRDc");
            macArray.add("afc/lrRl");
            macArray.add("caa6VZN4");
            macArray.add("aaa7/AQZ");
            macArray.add("afc/lqIr");
         }

         return macArray;
      }
   }

   private File getXFile(String homeDir, String fileName) {
      File lFile = new File(homeDir + File.separator + LUtil.getLicenseDir() + File.separator + fileName);
      if (!lFile.exists()) {
         URL fileUrl = this.getClass().getResource("/" + fileName);

         try {
            String fName = LUtil.getFileName(fileUrl);
            lFile = new File(fName);
         } catch (Exception var6) {
         }
      }

      return lFile;
   }

   private int meIamValidation(boolean iamPresent) {
      if (iamPresent && System.getProperty("product.home") == null) {
         return 1004;
      } else if (iamPresent && !new File(System.getProperty("product.home") + File.separator + "IT360Configured.lock").exists()) {
         return 1005;
      } else {
         return !iamPresent && new File(System.getProperty("product.home") + File.separator + "IT360Configured.lock").exists() ? 1006 : 0;
      }
   }
}
