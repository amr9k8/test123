package com.adventnet.persistence.internal;

import com.adventnet.db.persistence.SequenceGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.template.TemplateUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SequenceGeneratorRepository {
   private static Properties typeVsGen = new Properties();
   private static HashMap<String, SequenceGenerator> repository = new HashMap<>();
   private static final Logger OUT = Logger.getLogger(SequenceGeneratorRepository.class.getName());

   private SequenceGeneratorRepository() {
   }

   public static void put(String dataType, String genClassName) {
      typeVsGen.put(dataType, genClassName);
   }

   public static synchronized void add(String name, SequenceGenerator gen) {
      if (!repository.containsKey(name)) {
         repository.put(name, gen);
      }
   }

   public static void rename(String oldName, String newName, String dataType, String genClassName) throws PersistenceException {
      synchronized (SequenceGeneratorRepository.class) {
         SequenceGenerator gen = repository.remove(oldName);
         if (gen == null) {
            try {
               gen = createSequenceGenerator(oldName, dataType, genClassName);
            } catch (Exception var8) {
               throw new IllegalArgumentException(var8);
            }
         }

         gen.renameTo(newName);
         repository.put(newName, gen);
      }
   }

   public static SequenceGenerator remove(String name) {
      return repository.remove(name);
   }

   public static SequenceGenerator get(String name) {
      return repository.get(name);
   }

   public static SequenceGenerator getOrCreate(String name, String dataType) {
      SequenceGenerator gen = get(name);
      if (gen != null) {
         return gen;
      } else {
         try {
            gen = createSequenceGenerator(name, dataType, null);
            add(name, gen);
            return gen;
         } catch (Exception var4) {
            throw new IllegalArgumentException("Incorrect Sequence Generator Name {" + name + "}", var4);
         }
      }
   }

   public static void initGeneratorValues(String moduleName) throws PersistenceException {
      DataDictionary dd;
      try {
         dd = MetaDataUtil.getDataDictionary(moduleName);
      } catch (MetaDataException var6) {
         throw new PersistenceException("MetaDataException during initGeneratorValues", var6);
      }

      List<TableDefinition> tableDefs = dd.getTableDefinitions();
      int len = tableDefs.size();

      for (int i = 0; i < len; i++) {
         TableDefinition td = tableDefs.get(i);
         initGeneratorValues(td);
      }
   }

   public static void initGeneratorValues(TableDefinition td) throws PersistenceException {
      initGeneratorValues(td, null);
   }

   public static void initGeneratorValues(TableDefinition td, String templateInstanceID) throws PersistenceException {
      List<String> colNames = td.getColumnNames();
      int noOfCols = colNames.size();

      for (int j = 0; j < noOfCols; j++) {
         String colName = colNames.get(j);
         ColumnDefinition cd = td.getColumnDefinitionByName(colName);
         String dataType = cd.getDataType();
         UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
         if (uvg != null) {
            String generatorName;
            if (!uvg.isInstanceSpecificSequenceGeneratorEnabled()) {
               generatorName = uvg.getGeneratorName();
            } else {
               if (td.isTemplate() && templateInstanceID == null) {
                  throw new IllegalArgumentException("InstanceID can not be null, while creating sequence generator for template instance");
               }

               generatorName = uvg.getGeneratorNameForTemplateInstance(TemplateUtil.getTableName(td.getTableName(), templateInstanceID), cd.getColumnName());
            }

            synchronized (generatorName) {
               SequenceGenerator gen = get(generatorName);
               if (gen == null) {
                  try {
                     gen = createSequenceGenerator(generatorName, dataType, uvg.getGeneratorClass());
                     add(generatorName, gen);
                     OUT.log(Level.FINEST, " CREATED generator {0} for {1}", new Object[]{gen, generatorName});
                  } catch (Exception var14) {
                     throw new PersistenceException("Exception when creating SequenceGenerator", var14);
                  }
               } else {
                  OUT.log(Level.FINEST, "Generator for {0} already found : {1}", new Object[]{generatorName, gen});
               }
            }
         }
      }
   }

   private static SequenceGenerator createSequenceGenerator(String generatorName, String dataType, String genClassName) throws PersistenceException, IllegalAccessException, ClassNotFoundException, InstantiationException {
      OUT.log(Level.FINEST, " Creating generator for {0}.....", generatorName);
      if (genClassName == null) {
         genClassName = typeVsGen.getProperty(dataType);
      }

      OUT.log(Level.FINEST, " Generator className {0}.....", genClassName);
      SequenceGenerator gen = (SequenceGenerator)Class.forName(genClassName).newInstance();
      gen.init(generatorName);
      return gen;
   }

   public static void removeGeneratorValues(String moduleName) throws PersistenceException {
      DataDictionary dd;
      try {
         dd = MetaDataUtil.getDataDictionary(moduleName);
      } catch (MetaDataException var6) {
         throw new PersistenceException("Exception ", var6);
      }

      List<TableDefinition> tableDefns = dd.getTableDefinitions();
      int size = tableDefns.size();

      for (int i = size - 1; i >= 0; i--) {
         TableDefinition td = tableDefns.get(i);
         OUT.log(Level.FINEST, "****************************  TableDefinition ************ {0}", td.getTableName());
         removeGeneratorValues(td);
      }
   }

   public static void removeGeneratorValues(TableDefinition td, String templateInstanceID) throws PersistenceException {
      List<String> colNames = td.getColumnNames();
      int noOfCols = colNames.size();

      for (int j = 0; j < noOfCols; j++) {
         String colName = colNames.get(j);
         ColumnDefinition cd = td.getColumnDefinitionByName(colName);
         String dataType = cd.getDataType();
         UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
         if (uvg != null) {
            String generatorName;
            if (!uvg.isInstanceSpecificSequenceGeneratorEnabled() && templateInstanceID == null) {
               generatorName = uvg.getGeneratorName();
            } else {
               generatorName = uvg.getGeneratorNameForTemplateInstance(TemplateUtil.getTableName(td.getTableName(), templateInstanceID), cd.getColumnName());
            }

            SequenceGenerator gen = remove(generatorName);
            if (gen != null) {
               gen.cleanup();
               gen.remove();
               OUT.log(Level.FINEST, "Removed instance {0} for generatorName : {1}", new Object[]{gen, generatorName});
            } else {
               OUT.log(Level.FINEST, " Cannot removed SequenceGenerator for generatorName : {0} - sequencegenerator is null", generatorName);
            }
         }
      }
   }

   public static void removeGeneratorValues(TableDefinition td) throws PersistenceException {
      removeGeneratorValues(td, null);
   }

   static {
      typeVsGen.put("INTEGER", "com.adventnet.db.persistence.IntegerSequenceGenerator");
      typeVsGen.put("BIGINT", "com.adventnet.db.persistence.LongSequenceGenerator");
   }
}
