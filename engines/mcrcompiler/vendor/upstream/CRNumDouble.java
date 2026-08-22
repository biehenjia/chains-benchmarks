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

import java.math.BigInteger;
import net.sourceforge.interval.ia_math.RealInterval;

public class CRNumDouble implements CRNum {
  private double nNumber = 0.0;

  public Object clone() {
    CRNumDouble n = new CRNumDouble();
    n.nNumber = nNumber;
    return n;
  }

  public CRNumDouble() {
  }

  public CRNumDouble(String s) {
    nNumber = Double.parseDouble(s);
  }

  public CRNumDouble(int n) {
    nNumber = (double) n;
  }

  public CRNumDouble(long n) {
    nNumber = (double) n;
  }

  public CRNumDouble(float n) {
    nNumber = (double) n;
  }

  public CRNumDouble(double n) {
    nNumber = n;
  }

  public static CRNum ZERO = new CRNumDouble(0);
  public static CRNum ONE = new CRNumDouble(1);
  public static CRNum NEG_ONE = new CRNumDouble(-1);

  public static boolean isNumeric(String s) {
    try {
      Double.parseDouble(s);
      return true;
    } catch(NumberFormatException ex) {
      return false;
    }
  }

  public CRNum add(CRNum n) {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = nNumber + ((CRNumDouble) n).nNumber;
    return result;
  }

  public CRNum subtract(CRNum n) {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = nNumber - ((CRNumDouble) n).nNumber;
    return result;
  }

  public CRNum multiply(CRNum x) {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = nNumber * ((CRNumDouble) x).nNumber;
    return result;
  }

  public CRNum divide(CRNum x) {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = nNumber / ((CRNumDouble) x).nNumber;
    return result;
  }

  public CRNum remainder(CRNum x) {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = nNumber % ((CRNumDouble) x).nNumber;
    return result;
  }

  public CRNum pow(CRNum e) {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = Math.pow(nNumber, ((CRNumDouble) e).nNumber);
    return result;
  }

  public CRNum exp() {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = Math.exp(nNumber);
    return result;
  }

  public CRNum log() {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = Math.log(nNumber);
    return result;
  }

  public CRNum sin() {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = Math.sin(nNumber);
    return result;
  }

  public CRNum cos() {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = Math.cos(nNumber);
    return result;
  }

  public CRNum tan() {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = Math.tan(nNumber);
    return result;
  }

  public CRNum ctg() {
    CRNumDouble result = new CRNumDouble();
    result.nNumber = 1.0 / Math.tan(nNumber);
    return result;
  }

  public boolean equals(Object obj) {
    if(!(obj instanceof CRNumDouble))
      return false;
    else
      return nNumber == ((CRNumDouble) obj).nNumber;
  }

  public int compareTo(Object o) {
    CRNumDouble n = (CRNumDouble) o;
    return Double.compare(nNumber, n.nNumber);
  }

  public String toString() {
    return Double.toString(nNumber);
  }

  public int intValue() {
    return (int) nNumber;
  }

  public long longValue() {
    return (long) nNumber;
  }

  public float floatValue() {
    return (float) nNumber;
  }

  public double doubleValue() {
    return nNumber;
  }

@Override
public RealInterval intervalValue() {
	return null;
}
}
