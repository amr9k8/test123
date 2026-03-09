package com.adventnet.beans.criteriatable;

import com.adventnet.beans.criteriatable.events.AttributeModelListener;

public interface AttributeModel {
   int getAttributeCount();

   Attribute getAttribute(int var1);

   Attribute getAttributeByName(String var1);

   Attribute getAttributeByValue(Object var1);

   int getOperatorsCount();

   String getOperator(int var1);

   int getGroupingElementsCount();

   String getGroupingElement(int var1);

   void addAttributeModelListener(AttributeModelListener var1);

   void removeAttributeModelListener(AttributeModelListener var1);
}
