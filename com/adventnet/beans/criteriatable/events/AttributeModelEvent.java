package com.adventnet.beans.criteriatable.events;

import com.adventnet.beans.criteriatable.Attribute;
import com.adventnet.beans.criteriatable.AttributeModel;
import java.util.EventObject;

public class AttributeModelEvent extends EventObject {
   public static final int ADD = 0;
   public static final int DELETE = 1;
   private int type;
   private Attribute attr;

   public AttributeModelEvent(AttributeModel var1, Attribute var2, int var3) {
      super(var1);
      this.type = var3;
      this.attr = var2;
   }

   public int getType() {
      return this.type;
   }

   public Attribute getAttribute() {
      return this.attr;
   }
}
