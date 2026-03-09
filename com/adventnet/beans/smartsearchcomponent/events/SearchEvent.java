package com.adventnet.beans.smartsearchcomponent.events;

import com.adventnet.beans.criteriatable.Criteria;
import java.util.EventObject;

public class SearchEvent extends EventObject {
   Criteria criteria;
   Object searchTarget;

   public SearchEvent(Object var1, Criteria var2, Object var3) {
      super(var1);
      this.criteria = var2;
      this.searchTarget = var3;
   }

   public Criteria getCriteria() {
      return this.criteria;
   }

   public Object getSearchTarget() {
      return this.searchTarget;
   }
}
