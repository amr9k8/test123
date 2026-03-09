package com.adventnet.persistence.util;

import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.tree.ConfTree;
import com.zoho.conf.tree.ConfTreeBuilder;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DCManager {
   private static final String DC_PROPERTY_FILE = AppResources.SERVER_HOME + File.separator + "conf" + File.separator + "dynamic-column-types.props";
   private static final Logger LOGGER = Logger.getLogger(DCManager.class.getName());
   private static List<String> dcTypes = new ArrayList<>();
   private static ConfTree dcConfigurations = null;
   private static boolean validate = false;

   public static void initialize() throws IOException {
      if (!validate) {
         File dcPropFile = new File(DC_PROPERTY_FILE);
         if (!dcPropFile.exists()) {
            LOGGER.log(Level.INFO, "dynamic-column-types not defined at " + DC_PROPERTY_FILE);
         } else {
            dcConfigurations = ((ConfTreeBuilder)ConfTreeBuilder.confTree().fromConfFile(DC_PROPERTY_FILE)).build();
            dcTypes = dcConfigurations.getImmediateChildren();
            validate();
            LOGGER.log(Level.FINE, "dc-types defined :: {0}", dcConfigurations);
            LOGGER.log(Level.INFO, "dc-types defined in dynamic-column-types.props :: {0}", dcTypes);
         }
      }
   }

   public static List<String> getDCTypes() {
      return Collections.unmodifiableList(dcTypes);
   }

   public static ConfTree getAllPropsAsTree() {
      return dcConfigurations;
   }

   public static Properties getProps(String path) {
      if (dcTypes != null && !dcTypes.isEmpty()) {
         Properties props = new Properties();
         if (dcConfigurations.get(path + ".dcadapter") == null) {
            return null;
         } else {
            props.setProperty("dcadapter", dcConfigurations.get(path + ".dcadapter"));
            props.setProperty("dcsqlgenerator", dcConfigurations.get(path + ".dcsqlgenerator"));
            if (dcConfigurations.get(path + ".dcmhandler") != null) {
               props.setProperty("dcmhandler", dcConfigurations.get(path + ".dcmhandler"));
            }

            LOGGER.log(Level.FINE, "Returning props from DCManager.getProps() for path [{0}] and props [{1}]", new Object[]{path, props});
            return props;
         }
      } else {
         throw new IllegalArgumentException("dc-types are not defined in dynamic-column-types.props");
      }
   }

   private static void validate() {
      label50:
      for (String dcType : dcTypes) {
         ConfTree dcConfTree = dcConfigurations.getSubTree(dcType, true);
         List<String> definedDatabases = dcConfTree.getImmediateChildren();
         if (definedDatabases.contains("dcadapter")) {
            String dcadapter = dcConfTree.get("dcadapter");
            String dcsqlgenerator = dcConfTree.get("dcsqlgenerator");
            String dcmhandler = dcConfTree.get("dcmhandler");
            if (!definedDatabases.contains("mysql")) {
               dcConfigurations.put(dcType + ".mysql.dcadapter", dcadapter);
               dcConfigurations.put(dcType + ".mysql.dcsqlgenerator", dcsqlgenerator);
               dcConfigurations.put(dcType + ".mysql.dcmhandler", dcmhandler);
            }

            if (!definedDatabases.contains("postgres")) {
               dcConfigurations.put(dcType + ".postgres.dcadapter", dcadapter);
               dcConfigurations.put(dcType + ".postgres.dcsqlgenerator", dcsqlgenerator);
               dcConfigurations.put(dcType + ".postgres.dcmhandler", dcmhandler);
            }

            if (!definedDatabases.contains("mssql")) {
               dcConfigurations.put(dcType + ".mssql.dcadapter", dcadapter);
               dcConfigurations.put(dcType + ".mssql.dcsqlgenerator", dcsqlgenerator);
               dcConfigurations.put(dcType + ".mssql.dcmhandler", dcmhandler);
            }
         }

         definedDatabases.remove("dcadapter");
         definedDatabases.remove("dcsqlgenerator");
         definedDatabases.remove("dcmhandler");

         for (String database : definedDatabases) {
            if (dcConfTree.getSubTree(dcType + "." + database) == null || dcConfTree.getSubTree(dcType + "." + database).isEmpty()) {
               throw new IllegalArgumentException("Dynamic Column Handlers not found for type :: " + dcType + " database :: " + database);
            }

            String dcadapterx = dcConfTree.getSubTree(dcType + "." + database, true).get("dcadapter");
            String dcsqlgeneratorx = dcConfTree.getSubTree(dcType + "." + database, true).get("dcsqlgenerator");
            validateDCProps(dcType, database, dcadapterx, dcsqlgeneratorx);
         }

         Iterator var9 = PersistenceInitializer.getDatabases().iterator();

         String database;
         do {
            if (!var9.hasNext()) {
               continue label50;
            }

            database = (String)var9.next();
         } while (dcConfTree.getSubTree(dcType + "." + database) != null);

         throw new IllegalArgumentException("Dynamic Column Handlers not found for type :: " + dcType + " database :: " + database);
      }

      validate = true;
   }

   private static void validateDCProps(String dcType, String database, String dcadapter, String dcsqlgenerator) {
      if (dcadapter != null) {
         if (dcsqlgenerator != null) {
            LOGGER.log(Level.INFO, "All valid properties are available for dctype :: {0}, database :: {1}", new Object[]{dcType, database});
         } else {
            throw new IllegalArgumentException("Property [dcsqlgenerator] is missing for dctype :: " + dcType + ", database :: " + database);
         }
      } else {
         throw new IllegalArgumentException("Property [dcadapter] is missing for dctype :: " + dcType + ", database :: " + database);
      }
   }
}
