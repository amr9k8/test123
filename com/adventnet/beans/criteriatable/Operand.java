package com.adventnet.beans.criteriatable;

import java.io.Serializable;

public interface Operand extends Cloneable, Serializable {
   Operand and(Operand var1);

   Operand or(Operand var1);

   Operand negate();

   boolean isNegated();

   String getString();

   boolean isGroupStartsBeforeThis();

   boolean isGroupEndsAfterThis();

   void setGroupStartsBeforeThis(boolean var1);

   void setGroupEndsAfterThis(boolean var1);
}
