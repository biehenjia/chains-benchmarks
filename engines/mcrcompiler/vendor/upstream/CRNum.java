package mcrcompiler;
import net.sourceforge.interval.ia_math.RealInterval ;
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

public interface CRNum extends Cloneable, Comparable {
  // Any class implementing CRNum also needs to have the following static members.
  // They are called via reflection from CRNumFactory. Unfortunately Java doesn't
  // allow to have static methods and constructors in the interface...

  // REQUIRED *static* methods are:
  // <constructor>(String num);
  // boolean isNumeric(String num);

  // REQUIRED *static* variables are:
  // CRNum ZERO;
  // CRNum ONE;
  // CRNum NEG_ONE;

  public CRNum add(CRNum n);
  public CRNum subtract(CRNum n);
  public CRNum multiply(CRNum x);
  public CRNum divide(CRNum x);
  public CRNum remainder(CRNum x);
  public CRNum pow(CRNum e);
  public CRNum exp();
  public CRNum log();
  public CRNum sin();
  public CRNum cos();
  public CRNum tan();
  public CRNum ctg();
  public boolean equals(Object obj);
  public String toString();
  public int intValue();
  public long longValue();
  public float floatValue();
  public double doubleValue();
  public RealInterval intervalValue();
}
