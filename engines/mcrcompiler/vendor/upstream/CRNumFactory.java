package mcrcompiler;

/**
 * <p>Title: MCR Compiler</p>
 *
 * <p>Description: Multidimensional Chains of Recurrency Compiler</p>
 *
 * <p>Copyright: Copyright (c) 2003 University of Waterloo</p>
 *
 * <p>Company: University of Waterloo</p>
 *
 * @author Eugene Zima, Alexei Karpenko
 * @version 1.0
 */
import java.util.TreeMap;
import java.lang.reflect.Constructor;
import java.lang.reflect.*;

public class CRNumFactory {
  /*
     TreeMap myClasses = new TreeMap();

     public CRNumFactory() {
     }

     public void addClass(String name, Class clazz) {
    myClasses.put(name, clazz);
     }

     public CRNum newNum(String name, String num) {
    Class clazz = (Class) myClasses.get(name);
    CRNum result;
    Constructor [] constructors = clazz.getConstructors();
    for(int i = 0; i < constructors.length; i++) {
      Constructor c = constructors[i];
      Class[] paramTypes = c.getParameterTypes();
      if(paramTypes.length == 1 && paramTypes[0].equals(String.class)) {
        try {
          CRNum n = (CRNum) c.newInstance(new Object[] {num});
          return n;
        } catch(Exception ex) {
          System.err.println(ex);
        }
      }
    }
    return CRNum.ZERO;
     }
   */

  public static CRNum func(Class clazz, String funcname) {
    try {
      Method method = clazz.getMethod(funcname, null);
      CRNum n = (CRNum) method.invoke(null, null);
      return n;
    } catch(Exception ex) {
      System.err.println(ex);
    }

    return null;
  }

  public static CRNum var(Class clazz, String varname) {
    try {
      Field field = clazz.getField(varname);
      CRNum n = (CRNum) field.get(null);
      return n;
    } catch(Exception ex) {
      System.err.println(ex);
    }

    return null;
  }

  public static boolean isNumeric(Class clazz, String num) {
    try {
      Method method = clazz.getMethod("isNumeric", new Class [] {String.class});
      Boolean n = (Boolean) method.invoke(null, new Object [] {num});
      return n.booleanValue();
    } catch(Exception ex) {
      System.err.println(ex);
    }


    return false;
  }

  public static CRNum newNum(Class clazz, String num) {
    Constructor[] constructors = clazz.getConstructors();
    for(int i = 0; i < constructors.length; i++) {
      Constructor c = constructors[i];
      Class[] paramTypes = c.getParameterTypes();
      if(paramTypes.length == 1 && paramTypes[0].equals(String.class)) {
        try {
          CRNum n = (CRNum) c.newInstance(new Object[] {num});
          return n;
        } catch(Exception ex) {
          System.err.println(ex);
        }
      }
    }
    return null;
  }
}
