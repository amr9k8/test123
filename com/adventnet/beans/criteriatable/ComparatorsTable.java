package com.adventnet.beans.criteriatable;

import java.util.Hashtable;

public class ComparatorsTable extends Hashtable {
   public ComparatorsTable() {
      String[] var1 = new String[]{"contains", "does not contain", "equals", "does not equals", "begins with", "ends with"};
      String[] var2 = new String[]{"is", "is not", "is before", "is after"};
      String[] var3 = new String[]{"is", "is greater than", "is less than"};
      String[] var4 = new String[]{"is", "is not"};
      this.put(Attribute.STRING_TYPE, var1);
      this.put(Attribute.DATE_TYPE, var2);
      this.put(Attribute.INTEGER_TYPE, var3);
      this.put(Attribute.FLOAT_TYPE, var3);
      this.put(Attribute.DOUBLE_TYPE, var3);
      this.put(Attribute.LONG_TYPE, var3);
      this.put(Attribute.BOOLEAN_TYPE, var4);
      this.put(Attribute.OBJECT_TYPE, var1);
   }

   public void setDefaultComparatorsForType(Class var1, String[] var2) {
      if (var1 != null && var2 != null) {
         this.put(var1, var2);
      }
   }

   public String[] getDefaultComparatorsByType(Class var1) {
      return (String[])this.get(var1);
   }
}
