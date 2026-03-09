package com.manageengine.ads.fw.common.table.converter;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RowDataTransformer extends TransformerDataCollector implements DataConverter<Column, Object> {
   private static final Logger LOGGER = Logger.getLogger(RowDataTransformer.class.getName());
   private static final Map<Long, DataConverter<Column, Object>> CACHE = (Map<Long, DataConverter<Column, Object>>)CacheHandler.createCache(
      "ADSRowBasedTransformer", new ConcurrentHashMap()
   );

   public static DataConverter<Column, Object> getTransformer(Long transformerID) throws BaseStatusCode {
      Map<Long, DataConverter<Column, Object>> cache = (Map<Long, DataConverter<Column, Object>>)CacheHandler.get("ADSRowBasedTransformer");
      DataConverter<Column, Object> transformer = null;
      if (cache != null) {
         transformer = cache.get(transformerID);
      } else {
         cache = new HashMap<>();
      }

      if (transformer == null) {
         transformer = new RowDataTransformer(transformerID);
         cache.put(transformerID, transformer);
      }

      return transformer;
   }

   private RowDataTransformer(Long transformId) throws BaseStatusCode {
      super(transformId);
   }

   @Override
   public Object transform(Object value, Map<Column, Object> data, Map<Object, Object> additionalArgs) {
      if (this.transFormerDefaultArguments != null) {
         additionalArgs.put(ConversionConstants.DEFAULT_ARGS, this.transFormerDefaultArguments);
      }

      if (super.getClassName() != null && super.getMethodName() != null) {
         try {
            Class<?> dynamicClass = Class.forName(super.getClassName());
            Method dynamicMethod = dynamicClass.getDeclaredMethod(super.getMethodName(), Object.class, Map.class, Map.class);
            return dynamicMethod.invoke(dynamicClass.newInstance(), value, data, additionalArgs);
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception in transformer : ", (Throwable)var6);
         }
      }

      return value;
   }

   @Override
   protected void setTransFormerDefaultArguments(String[] transFormerDefaultArguments) {
      super.transFormerDefaultArguments = getColumns(transFormerDefaultArguments);
   }

   private static Column[] getColumns(String[] strings) {
      ArrayList<Column> columns = new ArrayList<>();

      for (String string : strings) {
         String[] parts = string.split("\\.", -1);
         if (parts.length == 2) {
            Column column = Column.getColumn(parts[0], parts[1]);
            columns.add(column);
         }
      }

      return columns.toArray(new Column[0]);
   }
}
