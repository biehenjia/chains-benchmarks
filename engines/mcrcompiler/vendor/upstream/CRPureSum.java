package mcrcompiler;

class CRPureSum extends CRObject {

  CRPureSum(Class numClass, int _iVarIndex) {
    super(numClass, _iVarIndex);
  }

  CRPureSum(Class numClass, int _iVarIndex, CRNum _dStart, CRNum _dStep) {
    super(numClass);
    iVarIndex = _iVarIndex;
    iLength = 2;
    rOperands = new CRObject[2];
    rOperands[0] = new CRNumber(numClass, _dStart);
    rOperands[1] = new CRNumber(numClass, _dStep);
  }

  CRObject Copy() {
    CRPureSum rNew = new CRPureSum(myNumClass, iVarIndex);

    rNew.iLength = iLength;

    CRObject[] rTmpOperands = new CRObject[iLength];

    for(int i = 0; i < iLength; i++) {
      rTmpOperands[i] = rOperands[i].Copy();
    }

    if(bInited) {
      CRNum[] dTmpFast = new CRNum[iLength];
      boolean[] bTmpNotNum = new boolean[iLength];

      for(int i = 0; i < iLength; i++) {
        dTmpFast[i] = dFastValues[i];
        bTmpNotNum[i] = bNotNumber[i];
      }

      rNew.dFastValues = dTmpFast;
      //rNew.bNotNumber = bNotNumber; // THIS IS A BUG
      rNew.bNotNumber = bTmpNotNum;   // CORRECTION
    }

    rNew.bInited = bInited;
    rNew.rOperands = rTmpOperands;

    return rNew;
  }

  CRObject AddTo(CRObject _pAdd) throws CRException { /* we assume that this.VarIndex >= _pAdd.VarIndex*/
    CRObject croResult = this.Copy();
    //return new CREx(CREx.Addition, this, _pAdd);

    int iAddIndex = _pAdd.getVarIndex();

    if(iAddIndex != getVarIndex()) {
      // we have to add constant expression (_pAdd) to our rOperands[0]

      CRObject rOperand = rOperands[0];
      try {
        if(rOperand.getVarIndex() > iAddIndex) {
          croResult.rOperands[0] = rOperand.AddTo(_pAdd);
        } else {
          //if(_pAdd instanceof CRNumber) {
          //  System.out.println("***************************************");
          //  return new CREx(CREx.Addition, this, _pAdd);
          //}
          croResult.rOperands[0] = _pAdd.AddTo(rOperand);
        }
        return croResult.SelfSimplify();
      } catch(CRException _e) {
        throw _e;
      }
    }

    if(_pAdd instanceof CRPureSum) {
      int iAddLength = _pAdd.getLength();
      int iNewLength;
      int iMinLength;

      if(iAddLength > iLength) {
        iNewLength = iAddLength;
        iMinLength = iLength;
      } else {
        iNewLength = iLength;
        iMinLength = iAddLength;
      }

      CRObject rAddOp, rOp;

      CRObject[] rArray = new CRObject[iNewLength];

      for(int i = 0; i < iMinLength; i++) {
        rOp = rOperands[i];
        rAddOp = _pAdd.getOperand(i);
        try {
          if(rOp.getVarIndex() > rAddOp.getVarIndex()) {
            rArray[i] = rOp.AddTo(rAddOp);
          } else {
            rArray[i] = rAddOp.AddTo(rOp);
          }
        } catch(CRException _e) {
          throw _e;
        }
      }

      if(iAddLength > iLength) {
        for(int i = iMinLength; i < iNewLength; i++) {
          rArray[i] = _pAdd.getOperand(i);
        }
        croResult.iLength = iAddLength;
      } else {
        for(int i = iMinLength; i < iNewLength; i++) {
          rArray[i] = rOperands[i];
        }
      }
      croResult.rOperands = rArray;
      return croResult.SelfSimplify();
    } else if(_pAdd instanceof CRPureProd) {
      CREx rRes = new CREx(myNumClass, CREx.Addition, this, _pAdd);
      return rRes.SelfSimplify();
    } else if(_pAdd instanceof CRTrig) {
      CREx rRes = new CREx(myNumClass, CREx.Addition, this, _pAdd);
      return rRes.SelfSimplify();
    }
    return croResult.SelfSimplify();

  }

  CRObject MulTo(CRObject _pMul) throws CRException { /* we assume that this.VarIndex >= _pAdd.VarIndex*/
    CRObject croResult = this.Copy();
    int iMulIndex = _pMul.getVarIndex();

    if(iMulIndex != iVarIndex) {
      // then we treat _pMul as constant
      for(int i = 0; i < iLength; i++) {
        CRObject rOperand = croResult.rOperands[i];
        try {
          CRObject pMul = _pMul.Copy();
          if(rOperand.getVarIndex() > iMulIndex) {
            croResult.rOperands[i] = rOperand.MulTo(pMul);
          } else {
            croResult.rOperands[i] = pMul.MulTo(rOperand);
          }
        } catch(CRException _e) {
          throw _e;
        }
      }
      return croResult.SelfSimplify();
    }

    if(_pMul instanceof CRPureSum) {
//			System.out.println("  Mul: "+toString()+_pMul.toString());
      int iMulLength = _pMul.getLength();
      if(iLength >= iMulLength) {
        // here we just have to multiply them
        int iNewLength = iLength + iMulLength - 1;
        int iNewIndex = iVarIndex;
        CRObject[] rResult = new CRObject[iNewLength];
        int n = iLength - 1;
        int m = iMulLength - 1;
        CRObject r1, r2;
        int iBound11, iBound12, iBound21, iBound22;

        for(int i = 0; i < iNewLength; i++) {
          r1 = new CRNumber(myNumClass, ZERO);
          iBound11 = MathFunction.max(0, i - m);
          iBound12 = MathFunction.min(i, n);
          for(int j = iBound11; j <= iBound12; j++) {
            r2 = new CRNumber(myNumClass, ZERO);
            iBound21 = i - j;
            iBound22 = MathFunction.min(i, m);
            for(int k = iBound21; k <= iBound22; k++) {
              CRObject rTemp1 = new CRNumber(myNumClass, CRNumFactory.newNum(myNumClass, Integer.toString(MathFunction.C(j, i - k))));
              CRObject rTemp11 = _pMul.getOperand(k).Copy();
              try {
                if(rTemp1.getVarIndex() > rTemp11.getVarIndex()) {
                  rTemp1 = rTemp1.MulTo(rTemp11);
                } else {
                  rTemp1 = rTemp11.MulTo(rTemp1.Copy());
                  //rTemp1 = rTemp11;
                }

                if(rTemp1.getVarIndex() > r2.getVarIndex()) {
                  r2 = rTemp1.AddTo(r2.Copy());
                  //r2 = rTemp1;
                } else {
                  CRObject t = r2.AddTo(rTemp1);
                  r2 = t;
                }
              } catch(CRException _e) {
                throw _e;
              }
            }
            CRObject rTemp2 = new CRNumber(myNumClass, CRNumFactory.newNum(myNumClass, Integer.toString(MathFunction.C(i, j))));
            CRObject t = r2.MulTo(rTemp2);
            r2 = t;
            CRObject rOperand = croResult.rOperands[j].Copy();
            try {
              if(r2.getVarIndex() > rOperand.getVarIndex()) {
                rTemp2 = r2.MulTo(rOperand);
              } else {
                rTemp2 = rOperand.MulTo(r2);

                //System.out.println("  rTemp2: " + rTemp2.toString());
              }
              if(r1.getVarIndex() > rTemp2.getVarIndex()) {
                t = r1.AddTo(rTemp2);
                r1 = t;
              } else {
                r1 = rTemp2.AddTo(r1.Copy());
                //System.out.println("  r1: "+r1.toString());

              }
            } catch(CRException _e) {
              throw _e;
            }
          }
          //System.out.println(r1.toString());
          rResult[i] = r1.Copy();
        } // of cycle on i (main)
        croResult.rOperands = rResult;
        croResult.iLength = iNewLength;
        croResult.iVarIndex = iNewIndex;
        return croResult.SelfSimplify();
      } else {
        try {
          return _pMul.MulTo(this).SelfSimplify();
        } catch(CRException _e) {
          throw _e;
        }

      }
    }

    else if(_pMul instanceof CRPureProd) {
      /*			throw new CRException("No realization of multiplying CRPureSum with CRPureProd");*/
      CREx rRes = new CREx(myNumClass, CREx.Multiplication, this, _pMul);
      return rRes.SelfSimplify();

    } else if(_pMul instanceof CRTrig) {
      /*			throw new CRException("No realization of adding CRPureSum to CRTrig");*/
      CREx rRes = new CREx(myNumClass, CREx.Multiplication, this, _pMul);
      return rRes.SelfSimplify();
    }
    return _pMul.SelfSimplify(); // dummy
  }

  CRObject InPower(CRObject _pPower) throws CRException {
    CRObject croResult = this.Copy();
    if(_pPower.getVarIndex() == -1) { // e.q. instanceof CRNumber
      int iPower = _pPower.ValueOf().intValue();
      int iAbsPower = iPower;
      if(iPower < 0) {
        iAbsPower = -iPower;
      }
      CRObject rMult = Copy();
      for(int i = 1; i < iAbsPower; i++) {
        croResult = croResult.MulTo(rMult.Copy());
        /*System.out.println(i+" "+rMult.toString());
             System.out.println(i+" "+toString());*/
      }
      if(iPower < 0) {
        CREx rRes = new CREx(myNumClass, CRObject.Division, new CRNumber(myNumClass, ONE), croResult);
        return rRes;
      }
      return croResult.SelfSimplify();

    } else {
      /*			throw new CRException("No realization of powering CRPureSum to something");*/
      CREx rRes = new CREx(myNumClass, CREx.Power, this, _pPower);
      return rRes.SelfSimplify();
    }
//		return this;
  }

  CRObject Ln() throws CRException {
    /*		throw new CRException("No realization of taking logarithm of CRPureSum");*/
    CREx rRes = new CREx(myNumClass, CREx.Ln, this);
    return rRes.SelfSimplify();

//		return this;
  }

  CRObject Exp() throws CRException {
    CRObject[] rArray = new CRObject[iLength];
    try {
      for(int i = 0; i < iLength; i++) {
        rArray[i] = rOperands[i].Exp();
      }
    } catch(CRException _e) {
      throw _e;
    }

    CRPureProd rResult = new CRPureProd(myNumClass, iVarIndex);

    rResult.setOperands(rArray);
    rResult.setLength(iLength);
    return rResult.SelfSimplify();
  }

  CRObject Trig(int arg) throws CRException {
    /*throw new CRException("Wrong operation Trig(PureSum)");*/
    CRObject rNewOp[] = new CRObject[iLength * 2];
    for(int i = 0; i < iLength; i++) {
      rNewOp[i] = rOperands[i].Trig(CRObject.Sin).Copy();
      rNewOp[i + iLength] = rOperands[i].Trig(CRObject.Cos).Copy();
    }
    CRTrig rRes = new CRTrig(myNumClass, iVarIndex, arg);
    rRes.setOperands(rNewOp);
    rRes.iLength = iLength * 2;
    return rRes.SelfSimplify();
  }

  void Shift(int _iVarIndex) {
    if(iVarIndex > _iVarIndex) {
      for(int i = 0; i < iLength; i++) {
        if(bNotNumber[i]) {
          rOperands[i].Shift(_iVarIndex);
          dFastValues[i] = rOperands[i].ValueOf();
        }
      }
    } else if(iVarIndex == _iVarIndex) {
      for(int i = 0; i < iLength - 1; i++) {
        dFastValues[i] = dFastValues[i].add(dFastValues[i + 1]);
      }
    }
  }

  CRObject SelfSimplify() {
    CRObject res;
    int i, j;
    CRObject[] croaTemp;

    j = iLength - 1;
    while((j > 0)
          && (rOperands[j] instanceof CRNumber)
          && (rOperands[j].ValueOf().compareTo(ZERO) == 0)) {
      j--;

    }
    if(j == 0) {
      res = rOperands[0].Copy();
    } else {
      croaTemp = new CRObject[j + 1];

      for(i = 0; i <= j; i++) {
        croaTemp[i] = rOperands[i];

      }
      rOperands = croaTemp;
      iLength = j + 1;

      res = this;
    }

    return res;
  }

  public String toString() {
    return "CRPureSum" + super.toString();
  }

  boolean isNotNumber() {
    return true;
  }

}
