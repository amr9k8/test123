package com.adventnet.persistence;

public interface DeepCloneable extends Cloneable {
   @Override
   Object clone() throws CloneNotSupportedException;
}
