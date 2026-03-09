package com.adventnet.db.persistence.metadata;

import com.adventnet.db.adapter.DTAdapter;
import com.adventnet.db.adapter.DTResultSetAdapter;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.adapter.DTTransformer;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataTypeValidator;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import com.zoho.conf.tree.ConfTree;
import com.zoho.conf.tree.ConfTreeBuilder;
import com.zoho.framework.utils.FileUtils;
import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DataTypeManager {
   private static final Logger LOGGER = Logger.getLogger(DataTypeManager.class.getName());
   private static String server_home = AppResources.SERVER_HOME;
   private static final String DATA_TYPE_CONF_DIR = server_home + File.separator + "conf" + File.separator + "udt";
   private static boolean validate = false;
   private static Map<String, DataTypeDefinition> dataTypeDefinitions = new HashMap<>();
   private static Map<String, Integer> sqlTypes = new HashMap<>();
   private static int sqlTypeVal = 5000;

   /** @deprecated */
   public static void initialize() throws Exception {
      initialize(null);
   }

   public static void initialize(String additionalDataTypeConfDir) throws Exception {
      if (!validate) {
         String dataTypeConfDir = DATA_TYPE_CONF_DIR;
         if (additionalDataTypeConfDir != null) {
            dataTypeConfDir = additionalDataTypeConfDir;
         }

         if (new File(dataTypeConfDir).exists()) {
            File[] dataTypeConfFiles = new File(dataTypeConfDir).listFiles(new DataTypeManager.DataTypeFileNameFilter());
            if (dataTypeConfFiles != null && dataTypeConfFiles.length > 0) {
               for (File dataTypeConfFile : dataTypeConfFiles) {
                  ConfTree datatypes = ((ConfTreeBuilder)ConfTreeBuilder.confTree().fromConfFile(dataTypeConfFile.getAbsolutePath())).build();
                  if (!Boolean.valueOf(PersistenceInitializer.getConfigurationValue("onSAS"))) {
                     if (!new File(dataTypeConfFile.getAbsolutePath() + ".digest").exists()) {
                        throw new RuntimeException("Digest file not found for configuration file :: " + dataTypeConfFile.getAbsolutePath());
                     }

                     String newDigest = FileUtils.getDigest(dataTypeConfFile.getAbsolutePath());
                     String oldDigest = new String(Files.readAllBytes(Paths.get(dataTypeConfFile.getAbsolutePath() + ".digest")));
                     if (!oldDigest.equals(newDigest)) {
                        if (!Configuration.getBoolean("development.mode", "false")) {
                           throw new RuntimeException("DataType Configuration File :: " + dataTypeConfFile.getAbsolutePath() + " is modified");
                        }

                        LOGGER.log(Level.SEVERE, "DataType Configuration File :: {0} is modified. Regenerate digest file.", dataTypeConfFile.getAbsolutePath());
                     }
                  }

                  loadDataTypes(datatypes);
               }

               LOGGER.log(Level.SEVERE, "DataTypes initialized from :: {0}", dataTypeConfDir);
            } else {
               LOGGER.log(Level.SEVERE, "No datatype configuration found in :: {0}", dataTypeConfDir);
            }
         } else {
            LOGGER.log(Level.SEVERE, "Data Type Configuration directory :: {0} not found", dataTypeConfDir);
         }
      }
   }

   private static void loadDataTypes(ConfTree datatypes) throws Exception {
      if (datatypes != null && !datatypes.isEmpty()) {
         for (String dataType : datatypes.getImmediateChildren()) {
            ConfTree dataTypeConfTree = datatypes.getSubTree(dataType, true);
            DataTypeDefinition udt = null;
            if (dataTypeConfTree != null && !dataTypeConfTree.isEmpty()) {
               try {
                  if (dataTypeConfTree.getSubTree(dataType + ".basic") != null && dataTypeConfTree.getSubTree(dataType + ".advanced") != null) {
                     throw new IllegalArgumentException("Configuration can be either basic or advanced");
                  }

                  if (dataTypeConfTree.getSubTree(dataType + ".basic") != null && !dataTypeConfTree.getSubTree(dataType + ".basic").isEmpty()) {
                     dataTypeConfTree = dataTypeConfTree.getSubTree(dataType + ".basic", true);
                     String baseType = dataTypeConfTree.get("baseType");
                     int maxLength = dataTypeConfTree.get("maxLength") != null ? Integer.parseInt(dataTypeConfTree.get("maxLength").trim()) : 0;
                     int precision = dataTypeConfTree.get("precision") != null ? Integer.parseInt(dataTypeConfTree.get("precision").trim()) : 0;
                     String allowedList = dataTypeConfTree.get("allowedList");
                     String allowedRangeFrom = dataTypeConfTree.get("allowedRangeFrom");
                     String allowedRangeTo = dataTypeConfTree.get("allowedRangeTo");
                     String allowedPattern = dataTypeConfTree.get("allowedPattern");
                     String defaultValueStr = dataTypeConfTree.get("defaultValue");
                     String validator = dataTypeConfTree.get("validator");
                     if (baseType == null) {
                        throw new IllegalArgumentException("Base Type is not defined for type :: " + dataType);
                     }

                     baseType = baseType.trim();
                     AllowedValues allowedValue = null;
                     if (allowedList != null && !allowedList.equals("")
                        || allowedRangeFrom != null && !allowedRangeFrom.equals("")
                        || allowedRangeTo != null && !allowedRangeTo.equals("")
                        || allowedPattern != null && !allowedPattern.equals("")) {
                        allowedValue = new AllowedValues();
                        if (allowedList != null) {
                           String[] splitValues = allowedList.trim().replaceAll("^[,\\s]+", "").split(",");

                           for (String value : splitValues) {
                              allowedValue.addValue(MetaDataUtil.convert(value.trim(), baseType));
                           }
                        } else if (allowedRangeFrom == null && allowedRangeTo == null) {
                           if (allowedPattern != null) {
                              allowedValue.setPattern(allowedPattern.trim());
                           }
                        } else {
                           if (allowedRangeFrom != null) {
                              allowedValue.setFromVal(MetaDataUtil.convert(allowedRangeFrom.trim(), baseType));
                           }

                           if (allowedRangeTo != null) {
                              allowedValue.setToVal(MetaDataUtil.convert(allowedRangeTo.trim(), baseType));
                           }
                        }
                     }

                     Object defaultValue = null;
                     if (defaultValueStr != null) {
                        defaultValue = MetaDataUtil.convert(defaultValueStr.trim(), baseType);
                     }

                     udt = new DataTypeDefinition(dataType, baseType, maxLength, precision, allowedValue, defaultValue);
                     if (validator != null) {
                        udt.setValidator((DataTypeValidator)getInstance(validator.trim()));
                     }
                  } else {
                     if (dataTypeConfTree.getSubTree(dataType + ".advanced") == null || dataTypeConfTree.getSubTree(dataType + ".advanced").isEmpty()) {
                        throw new IllegalArgumentException("Unknown Configuration " + dataTypeConfTree.getSubTree(dataType) + " for dataType :: " + dataType);
                     }

                     dataTypeConfTree = dataTypeConfTree.getSubTree(dataType + ".advanced", true);
                     if (dataTypeConfTree.get("meta") == null) {
                        throw new IllegalArgumentException("Meta not defined for advanced udt type :: " + dataType);
                     }

                     DataTypeMetaInfo dtmi = (DataTypeMetaInfo)getInstance(dataTypeConfTree.get("meta").trim());
                     udt = new DataTypeDefinition(dataType, dtmi);
                     List<String> udtInterfaces = new ArrayList<>();
                     udtInterfaces.add("dtadapter");
                     udtInterfaces.add("dtsqlgenerator");
                     udtInterfaces.add("dtresultsetadapter");
                     udtInterfaces.add("dttransformer");
                     List<String> definedDatabases = dataTypeConfTree.getImmediateChildren();
                     if (definedDatabases.containsAll(udtInterfaces)) {
                        definedDatabases.clear();
                        definedDatabases.add("postgres");
                        definedDatabases.add("mysql");
                        definedDatabases.add("mssql");
                     } else {
                        definedDatabases.remove("meta");
                        definedDatabases.remove("dtadapter");
                        definedDatabases.remove("dtsqlgenerator");
                        definedDatabases.remove("dtresultsetadapter");
                        definedDatabases.remove("dttransformer");
                     }

                     buildAdvancedTypes(definedDatabases, dataTypeConfTree, dataType);

                     for (String database : definedDatabases) {
                        initializeInstances(dataTypeConfTree.getSubTree("advanced." + database, true), database, udt);
                     }
                  }
               } catch (IllegalArgumentException var20) {
                  if (AppResources.IGNORE_UDT_ON_MISCONFIGURATION.equalsIgnoreCase("true")) {
                     LOGGER.log(Level.WARNING, "Exception while loading data type :: " + dataType);
                     LOGGER.log(Level.WARNING, var20.getMessage(), (Throwable)var20);
                     continue;
                  }

                  throw var20;
               }

               dataType = dataType.toUpperCase(Locale.ENGLISH);
               if (udt != null) {
                  if (dataTypeDefinitions.containsKey(dataType)) {
                     throw new IllegalArgumentException("DataType :: " + dataType + " already defined");
                  }

                  udt.validate();
                  dataTypeDefinitions.put(dataType, udt);
                  if (udt.getMeta() != null) {
                     sqlTypes.put(dataType, new Integer(sqlTypeVal++));
                  }

                  LOGGER.log(Level.INFO, "Loaded data type :: {0}", udt.getDataType());
               }
            }
         }

         validate = true;
      }
   }

   private static Object getInstance(String className) throws Exception {
      try {
         return Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
      } catch (ClassNotFoundException var2) {
         throw new IllegalArgumentException(var2.getMessage(), var2);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while trying to instantiate Object for class :: {0} with exception {1}", new Object[]{className, var3});
         throw var3;
      }
   }

   public static DataTypeDefinition getDataTypeDefinition(int sqlType) {
      for (String dataType : dataTypeDefinitions.keySet()) {
         DataTypeDefinition dtd = getDataTypeDefinition(dataType);
         if (getSQLType(dataType) == sqlType) {
            return dtd;
         }
      }

      return null;
   }

   public static DataTypeDefinition getDataTypeDefinition(String dataType) {
      if (dataType != null) {
         return dataTypeDefinitions.get(dataType.toUpperCase(Locale.ENGLISH));
      } else if (Configuration.getString("nodatatype.throw.exception", "true").equalsIgnoreCase("true")) {
         throw new IllegalArgumentException("Datatype cannot be null.");
      } else {
         return null;
      }
   }

   public static DataTypeDefinition getDataType(String dataType) {
      return getDataTypeDefinition(dataType);
   }

   public static List<String> getDataTypes() {
      List<String> dataTypes = new ArrayList<>();
      Iterator<String> iterator = dataTypeDefinitions.keySet().iterator();

      while (iterator.hasNext()) {
         dataTypes.add(iterator.next());
      }

      return dataTypes;
   }

   public static boolean isDataTypeSupported(int sqlType) {
      return sqlTypes.containsValue(sqlType);
   }

   public static boolean isDataTypeSupported(String dataTypeName) {
      if (dataTypeName != null) {
         return dataTypeDefinitions.containsKey(dataTypeName.toUpperCase(Locale.ENGLISH));
      } else {
         throw new IllegalArgumentException("Datatype cannot be null.");
      }
   }

   public static synchronized void addDataType(String dataType, DataTypeDefinition udtDefinition) throws IOException {
      if (!udtDefinition.isValidated()) {
         udtDefinition.validate();
      }

      dataType = dataType.toUpperCase(Locale.ENGLISH);
      if (dataTypeDefinitions.containsKey(dataType)) {
         throw new IllegalArgumentException("DataType :: " + dataType + " is already defined.");
      } else {
         File dataTypeFile = new File(DATA_TYPE_CONF_DIR + File.separator + UUID.randomUUID().toString() + ".dt");

         while (dataTypeFile.exists()) {
            dataTypeFile = new File(DATA_TYPE_CONF_DIR + File.separator + UUID.randomUUID().toString() + ".dt");
         }

         Properties p = new Properties();
         if (udtDefinition.getBaseType() != null) {
            p.setProperty(dataType + ".basic.baseType", udtDefinition.getBaseType());
            p.setProperty(dataType + ".basic.maxLength", "" + udtDefinition.getMaxLength());
            p.setProperty(dataType + ".basic.precision", "" + udtDefinition.getPrecision());
            if (udtDefinition.getAllowedValues() != null) {
               if (udtDefinition.getAllowedValues().getValueList() != null && udtDefinition.getAllowedValues().getValueList().size() != 0) {
                  p.setProperty(dataType + ".basic.allowedList", getAllowedList(udtDefinition.getAllowedValues()));
               } else if (udtDefinition.getAllowedValues().getFromVal() == null && udtDefinition.getAllowedValues().getToVal() == null) {
                  if (udtDefinition.getAllowedValues().getPattern() != null) {
                     p.setProperty(dataType + ".basic.allowedPattern", udtDefinition.getAllowedValues().getPattern());
                  }
               } else {
                  if (udtDefinition.getAllowedValues().getFromVal() != null) {
                     p.setProperty(dataType + ".basic.allowedRangeFrom", udtDefinition.getAllowedValues().getFromVal().toString());
                  }

                  if (udtDefinition.getAllowedValues().getToVal() != null) {
                     p.setProperty(dataType + ".basic.allowedRangeTo", udtDefinition.getAllowedValues().getToVal().toString());
                  }
               }
            }

            if (udtDefinition.getDefaultValue() != null) {
               p.setProperty(dataType + ".basic.defaultValue", udtDefinition.getDefaultValue().toString());
            }

            if (udtDefinition.getValidator() != null) {
               p.setProperty(dataType + ".basic.validator", udtDefinition.getValidator().getClass().getCanonicalName());
            }
         } else if (udtDefinition.getMeta() != null) {
            throw new IllegalArgumentException("Advanced UDT cannot be created dynamically.");
         }

         try {
            FileUtils.writeToFile(dataTypeFile, p, null);
            FileUtils.generateDigestFile(dataTypeFile.getAbsolutePath());
         } catch (IOException var5) {
            LOGGER.log(Level.SEVERE, "Problem while writing new data type conf file for type :: " + dataType);
            FileUtils.deleteFile(dataTypeFile);
            throw var5;
         }

         dataTypeDefinitions.put(dataType, udtDefinition);
      }
   }

   private static void buildAdvancedTypes(List<String> definedDatabases, ConfTree dataTypeConfTree, String datatype) {
      if (!dataTypeConfTree.isEmpty()) {
         for (String database : definedDatabases) {
            String[] udtClasses = new String[]{"dtadapter", "dtsqlgenerator", "dtresultsetadapter", "dttransformer"};

            for (String udtClass : udtClasses) {
               if (dataTypeConfTree.getSubTree("advanced." + database + "." + udtClass) == null
                  || dataTypeConfTree.getSubTree("advanced." + database + "." + udtClass).isEmpty()) {
                  if (dataTypeConfTree.get(udtClass) == null) {
                     throw new IllegalArgumentException("Property [" + udtClass + "] not defined for type :: " + datatype + " database:: " + database);
                  }

                  dataTypeConfTree.put("advanced." + database + "." + udtClass, dataTypeConfTree.get(udtClass));
               }
            }
         }
      }
   }

   private static void initializeInstances(ConfTree confTree, String database, DataTypeDefinition udtDefinition) throws Exception {
      if (!confTree.isEmpty()) {
         String dtadapter = confTree.get("dtadapter").trim();
         String dtsqlgenerator = confTree.get("dtsqlgenerator").trim();
         String dtresultsetadapter = confTree.get("dtresultsetadapter").trim();
         String dttransformer = confTree.get("dttransformer").trim();
         udtDefinition.setDTAdapter((DTAdapter)getInstance(dtadapter), database);
         udtDefinition.setDTSQLGenerator((DTSQLGenerator)getInstance(dtsqlgenerator), database);
         udtDefinition.setDTResultSetAdapter((DTResultSetAdapter)getInstance(dtresultsetadapter), database);
         udtDefinition.setDTTransformer((DTTransformer)getInstance(dttransformer), database);
      }
   }

   private static String getAllowedList(AllowedValues allowedValues) {
      StringBuilder sb = new StringBuilder();
      List<?> allowedList = allowedValues.getValueList();

      for (int i = 0; i < allowedList.size(); i++) {
         sb.append(allowedList.get(i));
         if (i < allowedList.size() - 1) {
            sb.append(",");
         }
      }

      return sb.toString();
   }

   public static void validateDataTypes(Connection conn, String dbType) {
      for (String dataType : dataTypeDefinitions.keySet()) {
         DataTypeDefinition dataTypeDefinition = dataTypeDefinitions.get(dataType);
         dataTypeDefinition.validateDTAdapters(conn, dbType);
      }
   }

   public static void reload() throws Exception {
      unload();
      initialize(null);
   }

   public static void unload() {
      validate = false;
      if (!dataTypeDefinitions.isEmpty()) {
         dataTypeDefinitions.clear();
      }

      if (!sqlTypes.isEmpty()) {
         sqlTypes.clear();
      }
   }

   public static int getSQLType(String dataType) {
      return sqlTypes.get(dataType.toUpperCase(Locale.ENGLISH)) != null ? sqlTypes.get(dataType.toUpperCase(Locale.ENGLISH)) : -9999;
   }

   static class DataTypeFileNameFilter implements FileFilter {
      @Override
      public boolean accept(File pathname) {
         return pathname.getName().endsWith(".dt");
      }
   }
}
