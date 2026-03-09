package com.adventnet.beans.criteriatable;

import com.adventnet.beans.criteriatable.events.AttributeModelEvent;
import com.adventnet.beans.criteriatable.events.AttributeModelListener;
import java.util.Date;
import java.util.EventListener;
import java.util.Vector;
import javax.swing.SpinnerDateModel;
import javax.swing.event.EventListenerList;

public class DefaultAttributeModel implements AttributeModel {
   Vector attributes;
   public static final String AND = "AND";
   public static final String OR = "OR";
   private static final int OPERATOR_COUNT = 2;
   private EventListenerList listeners = new EventListenerList();
   // $VF: synthetic field
   static Class class$com$adventnet$beans$criteriatable$events$AttributeModelListener;

   public DefaultAttributeModel() {
      this.attributes = new Vector();
      this.init();
   }

   public DefaultAttributeModel(Vector var1) {
      if (var1 != null) {
         this.attributes = var1;
      }
   }

   private void init() {
      this.addAttribute(
         new Attribute(
            "Subject", "subject", new String[]{"starts with", "ends with"}, new ComboValueEditor(new Object[]{"personal", "important", "confidance"})
         )
      );
      this.addAttribute(new Attribute("Age", new Integer(23), Attribute.INTEGER_TYPE));
      this.addAttribute(new Attribute("Temperature", new Float(35.5), Attribute.FLOAT_TYPE));
      this.addAttribute(new Attribute("To", "to", Attribute.STRING_TYPE));
      this.addAttribute(new Attribute("Sent Date", new Date(), Attribute.DATE_TYPE));
      this.addAttribute(new Attribute("DOB", new Date(), Attribute.DATE_TYPE, new SpinnerValueEditor(new SpinnerDateModel())));
      this.addAttribute(new Attribute("State", "state", Attribute.BOOLEAN_TYPE));
   }

   public Attribute getAttribute(int var1) {
      return (Attribute)this.attributes.elementAt(var1);
   }

   public int getAttributeCount() {
      return this.attributes.size();
   }

   public String getOperator(int var1) {
      if (var1 == 0) {
         return "AND";
      } else {
         return var1 == 1 ? "OR" : null;
      }
   }

   public int getOperatorsCount() {
      return 2;
   }

   public String getGroupingElement(int var1) {
      return null;
   }

   public int getGroupingElementsCount() {
      return 0;
   }

   public void addAttribute(Attribute var1) {
      this.attributes.add(var1);
      AttributeModelEvent var2 = new AttributeModelEvent(this, var1, 0);
      this.fireAttributeModelEvent(var2);
   }

   public void removeAttribute(Attribute var1) {
      this.attributes.remove(var1);
      AttributeModelEvent var2 = new AttributeModelEvent(this, var1, 1);
      this.fireAttributeModelEvent(var2);
   }

   public void addAttributeModelListener(AttributeModelListener var1) {
      this.listeners
         .add(
            class$com$adventnet$beans$criteriatable$events$AttributeModelListener == null
               ? (
                  class$com$adventnet$beans$criteriatable$events$AttributeModelListener = class$(
                     "com.adventnet.beans.criteriatable.events.AttributeModelListener"
                  )
               )
               : class$com$adventnet$beans$criteriatable$events$AttributeModelListener,
            var1
         );
   }

   public void removeAttributeModelListener(AttributeModelListener var1) {
      this.listeners
         .remove(
            class$com$adventnet$beans$criteriatable$events$AttributeModelListener == null
               ? (
                  class$com$adventnet$beans$criteriatable$events$AttributeModelListener = class$(
                     "com.adventnet.beans.criteriatable.events.AttributeModelListener"
                  )
               )
               : class$com$adventnet$beans$criteriatable$events$AttributeModelListener,
            var1
         );
   }

   protected void fireAttributeModelEvent(AttributeModelEvent var1) {
      EventListener[] var2 = this.listeners
         .getListeners(
            class$com$adventnet$beans$criteriatable$events$AttributeModelListener == null
               ? (
                  class$com$adventnet$beans$criteriatable$events$AttributeModelListener = class$(
                     "com.adventnet.beans.criteriatable.events.AttributeModelListener"
                  )
               )
               : class$com$adventnet$beans$criteriatable$events$AttributeModelListener
         );

      for (int var3 = 0; var3 < var2.length; var3++) {
         ((AttributeModelListener)var2[var3]).attributeModelChanged(var1);
      }
   }

   public Attribute getAttributeByName(String var1) {
      for (int var2 = 0; var2 < this.attributes.size(); var2++) {
         Attribute var3 = this.getAttribute(var2);
         if (var3.toString().equals(var1)) {
            return var3;
         }
      }

      return null;
   }

   public Attribute getAttributeByValue(Object var1) {
      for (int var2 = 0; var2 < this.attributes.size(); var2++) {
         Attribute var3 = this.getAttribute(var2);
         if (var3.getValueObject().equals(var1)) {
            return var3;
         }
      }

      return null;
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
