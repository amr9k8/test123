package com.adventnet.tools.update.util;

import java.util.Hashtable;
import java.util.List;
import java.util.Vector;

public class GroupingFunction {
   private List groupNames = null;
   private List groupingFilters = null;

   public void setFilters(List groupNames, List groupingFilters) {
      if (groupNames.size() != groupingFilters.size()) {
         throw new IllegalArgumentException("The Group Names and Grouping Filters are not of equal size");
      } else {
         this.groupNames = groupNames;
         this.groupingFilters = groupingFilters;
      }
   }

   public Hashtable groupElements(List elements) {
      Hashtable table = new Hashtable();
      if (this.groupNames != null) {
         EnhancedFileFilter[] filters = this.groupingFilters.toArray(new EnhancedFileFilter[0]);
         int noOfElements = elements.size();
         int noOfGroups = this.groupNames.size();

         for (int i = 0; i < noOfElements; i++) {
            String fileName = (String)elements.get(i);

            for (int j = 0; j < noOfGroups; j++) {
               String groupName = (String)this.groupNames.get(j);
               if (filters[j].accept(fileName)) {
                  Vector vect = (Vector)table.get(groupName);
                  if (vect == null) {
                     vect = new Vector();
                     table.put(groupName, vect);
                  }

                  vect.add(fileName);
                  break;
               }
            }
         }
      } else {
         Vector vect = new Vector();
         vect.addAll(elements);
         table.put("File List", vect);
      }

      return table;
   }
}
