package com.zoho.waf.util.format;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;

public final class DataFormatUtil {
   public static Collection<DataFormat> toDataCollection(Map<?, ? extends DataFormattable> map, FormatFactory formatter) {
      Collection<DataFormat> dataCollection = new ArrayList<>(map.size());

      for (DataFormattable data : map.values()) {
         DataFormat configurationData = data.getData(formatter);
         dataCollection.add(configurationData);
      }

      return dataCollection;
   }

   public static Collection<DataFormat> toDataCollection(Collection<? extends DataFormattable> collection, FormatFactory formatter) {
      Collection<DataFormat> dataCollection = new ArrayList<>(collection.size());

      for (DataFormattable dataFormattable : collection) {
         dataCollection.add(dataFormattable.getData(formatter));
      }

      return dataCollection;
   }
}
