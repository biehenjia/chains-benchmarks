package mcrcompiler;

import net.sourceforge.interval.ia_math.IAMath ;
import net.sourceforge.interval.ia_math.RealInterval ;


public class CRNumInterval implements CRNum{
	private RealInterval nNumber = new RealInterval(0.0,0.0);
	
    public Object clone() {
	    CRNumInterval n = new CRNumInterval();
	    n.nNumber = (RealInterval)this.nNumber.clone();
	    return n;
	}
    
    //version where lo and hi are set manually to be equal to eachother
    public CRNumInterval() {
    }

    public CRNumInterval(String s) {
      nNumber = new RealInterval(Double.parseDouble(s),Double.parseDouble(s));
    }

    public CRNumInterval(int n) {
      nNumber = new RealInterval((double) n,(double) n);
    }

    public CRNumInterval(long n) {
      nNumber = new RealInterval((double) n,(double) n);
    }

    public CRNumInterval(float n) {
      nNumber = new RealInterval((double) n,(double) n);
    }

    public CRNumInterval(double n) {
      nNumber = new RealInterval(n,n);
    }
    
    //old version
//    public CRNumInterval() {
//    }
//
//    public CRNumInterval(String s) {
//      nNumber = new RealInterval(Double.parseDouble(s));
//    }
//
//    public CRNumInterval(int n) {
//      nNumber = new RealInterval((double) n);
//    }
//
//    public CRNumInterval(long n) {
//      nNumber = new RealInterval((double) n);
//    }
//
//    public CRNumInterval(float n) {
//      nNumber = new RealInterval((double) n);
//    }
//
//    public CRNumInterval(double n) {
//      nNumber = new RealInterval(n);
//    }

    public static CRNum ZERO = new CRNumInterval(0);
    public static CRNum ONE = new CRNumInterval(1);
    public static CRNum NEG_ONE = new CRNumInterval(-1);

    public static boolean isNumeric(String s) {
    	try {
          Double.parseDouble(s);
          return true;
        } catch(NumberFormatException ex) {
          return false;
        }
    }
    
    public boolean equals(Object obj) {
        if(!(obj instanceof CRNumInterval))
          return false;
        else
          return nNumber.equals(((CRNumInterval)obj).nNumber);
      }

	@Override
	public int compareTo(Object o) {
		double t = (this.nNumber.hi() + this.nNumber.lo())/2 ;
		double oth = (((CRNumInterval)o).nNumber.hi() + ((CRNumInterval)o).nNumber.lo())/2 ;
		return Double.compare(t,oth);
	}

	@Override
	public CRNum add(CRNum n) {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.add(this.nNumber, ((CRNumInterval)n).nNumber);
		return result;
	}

	@Override
	public CRNum subtract(CRNum n) {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.sub(this.nNumber, ((CRNumInterval)n).nNumber);
		return result;
	}

	@Override
	public CRNum multiply(CRNum x) {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.mul(this.nNumber, ((CRNumInterval)x).nNumber);
		return result;
	}

	@Override
	public CRNum divide(CRNum x) {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.div(this.nNumber, ((CRNumInterval)x).nNumber);
		return result;
	}

	@Override
	public CRNum remainder(CRNum x) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public CRNum pow(CRNum e) {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.power(this.nNumber, ((CRNumInterval)e).nNumber);
		return result;
	}

	@Override
	public CRNum exp() {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.exp(this.nNumber);
		return result;
	}

	@Override
	public CRNum log() {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.log(this.nNumber);
		return result;
	}

	@Override
	public CRNum sin() {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.sin(this.nNumber);
		return result;
	}

	@Override
	public CRNum cos() {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.cos(this.nNumber);
		return result;
	}

	@Override
	public CRNum tan() {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.tan(this.nNumber);
		return result;
	}

	@Override
	public CRNum ctg() {
		CRNumInterval result = new CRNumInterval();
		result.nNumber = IAMath.div(new RealInterval(1),IAMath.tan(this.nNumber));
		return result;
	}
	
	public String toString() {
		double mid = (nNumber.hi() + nNumber.lo())/2 ;
		double interval = Math.abs(nNumber.hi() - mid) ;
		return (String.format("%.5f",mid) + " +/- " + String.format("%9.5E",interval));
	}

	@Override
	public int intValue() {
		double t = (nNumber.hi() + nNumber.lo())/2 ;
		return (int)t;
	}

	@Override
	public long longValue() {
		double t = (nNumber.hi() + nNumber.lo())/2 ;
		return (long)t;
	}

	@Override
	public float floatValue() {
		double t = (nNumber.hi() + nNumber.lo())/2 ;
		return (float)t;
	}

	@Override
	public double doubleValue() {
		double t = (nNumber.hi() + nNumber.lo())/2 ;
		return t;
	}
	
	public RealInterval intervalValue() {
		return nNumber;
	}

}
