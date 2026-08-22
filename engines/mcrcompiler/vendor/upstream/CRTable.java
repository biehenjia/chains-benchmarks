package mcrcompiler;

import java.util.*;

//
//
// CRTable
//
//
class CRTable {

  static Vector data;
  boolean initialized = false;

  CRTable() {

    if(!initialized) {
      data = new Vector();
      initialized = true;
    }

  }

  int size() {
    return data.size();
  }

  void put(CRVariable arg) {
    if(found(arg.getName()) == -1) {
      data.addElement(arg);
    } else {
      data.setElementAt(arg, found(arg.getName()));
    }
  }

  int found(String Name) {
    int i;
    CRVariable crvTemp;

    for(i = 0; i < data.size(); i++) {
      crvTemp = (CRVariable) data.elementAt(i);
      if(crvTemp.getName().equals(Name)) {
        return i;
      }
    }

    return -1;
  }

  CRVariable get(int i) {

    return(CRVariable) data.elementAt(i);
  }

}
