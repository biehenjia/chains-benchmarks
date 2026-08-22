package mcrcompiler;

//
//
// CRTrig
//
//
class CRTrig extends CRObject {

  int type; //Necessary for storing type of chain : sin,cos,tg,ctg

  CRTrig(Class numClass, int _iVarIndex, int type) {
    super(numClass, _iVarIndex);
    this.type = type;
  }

  CRObject Copy() {
    CRObject[] croTemp;

    CRTrig rNew = new CRTrig(myNumClass, iVarIndex, type);

    rNew.iLength = iLength;

    croTemp = new CRObject[iLength];

    for(int i = 0; i < iLength; i++) {
      croTemp[i] = rOperands[i].Copy();
    }

    if(bInited) {
      CRNum[] dTmpFast = new CRNum[iLength];
      boolean[] bTmpNotNum = new boolean[iLength];
      for(int i = 0; i < iLength; i++) {
        dTmpFast[i] = dFastValues[i];
        bTmpNotNum[i] = bNotNumber[i];
      }
      rNew.bInited = true;
      rNew.dFastValues = dTmpFast;
      //rNew.bNotNumber = bNotNumber; // THIS IS A BUG
      rNew.bNotNumber = bTmpNotNum;   // CORRECTION
    }

    rNew.rOperands = croTemp;

    return rNew;
  }

  CRObject AddTo(CRObject _pAdd) throws CRException {
    return new CREx(myNumClass, CRObject.Addition, this, _pAdd);
  }

  CRObject MulTo(CRObject _pMul) throws CRException {
    CRObject res; //sin=102, cos=103, tan=104, cot=105
    CRObject croTemp;
    CRObject[] croaTemp, o1, o2, croaRes;
    int L, i;

    System.out.print("");
    if(iVarIndex != _pMul.iVarIndex) {
      /*_PMul can be interpretted like number*/
      if((type == CRObject.Sin) || (type == CRObject.Cos)) {
        res = new CRTrig(myNumClass, iVarIndex, type); //-----------here 2nd,3rd
        croaTemp = new CRObject[iLength];

        for(i = 0; i < iLength; i++) {
          croaTemp[i] = rOperands[i].Copy();

        }
        if(croaTemp[0].getVarIndex() > _pMul.getVarIndex()) {
          try {
            croTemp = croaTemp[0].MulTo(_pMul).Copy();
          } catch(CRException _e) {
            throw _e;
          }
        } else {
          try {
            croTemp = _pMul.Copy().MulTo(croaTemp[0]).Copy();
          } catch(CRException _e) {
            throw _e;
          }
        }
        croaTemp[0] = croTemp;

        if(croaTemp[iLength / 2].getVarIndex() > _pMul.getVarIndex()) {
          try {
            croTemp = croaTemp[iLength / 2].MulTo(_pMul).Copy();
          } catch(CRException _e) {
            throw _e;
          }
        } else {
          try {
            croTemp = _pMul.Copy().MulTo(croaTemp[iLength / 2]).Copy();
          } catch(CRException _e) {
            throw _e;
          }
        }
        croaTemp[iLength / 2] = croTemp;

        res.rOperands = croaTemp;
        res.iLength = iLength;
      } else {

        /*Can't be multiplied*/
        res = new CREx(myNumClass, CRObject.Multiplication, this, _pMul);
      }
    } else {
      //if(true) return new CREx(CRObject.Multiplication, this, _pMul);
      if(_pMul instanceof CRPureProd) {
        res = new CRTrig(myNumClass, iVarIndex, type);
        if(iLength / 2 > _pMul.getLength()) {
          o1 = rOperands;
          o2 = CorrectP(_pMul.getOperands(), iLength / 2);
          L = iLength / 2;
        } else
        if(iLength / 2 < _pMul.getLength()) {
          //if(true) return new CREx(CRObject.Multiplication, this, _pMul);
          o1 = CorrectT(rOperands, _pMul.getLength()); /////-----here
          o2 = _pMul.getOperands();
          L = _pMul.getLength();
        } else { /*equals*/
          o1 = rOperands;
          o2 = _pMul.getOperands();
          L = iLength / 2;
        }
        croaRes = new CRObject[L * 2];
        for(i = 0; i < L; i++) {
          if(o1[i].getVarIndex() >= o2[i].getVarIndex()) {

            try {
              croaRes[i] = o1[i].MulTo(o2[i]);
            } catch(CRException _e) {
              throw _e;
            }

          } else {

            try {
              croaRes[i] = o2[i].MulTo(o1[i]);
              //croaRes[i] = o2[i].Copy().MulTo(o1[i]); // EXPERIMENT
            } catch(CRException _e) {
              throw _e;
            }

          }
          /*if-else*/
          if(o1[i + L].getVarIndex() >= o2[i].getVarIndex()) {

            try {
              croaRes[i + L] = o1[i + L].MulTo(o2[i]);
            } catch(CRException _e) {
              throw _e;
            }

          } else {

            try {
              croaRes[i + L] = o2[i].MulTo(o1[i + L]);
            } catch(CRException _e) {
              throw _e;
            }
          }
          /*if-else*/
        }
        /*for*/
        res.setLength(L * 2);
        res.setOperands(croaRes);
      } else {
        res = new CREx(myNumClass, CRObject.Multiplication, this, _pMul);
      }
    }

    return res.SelfSimplify();
  }

  CRObject InPower(CRObject _pPower) throws CRException {
    return new CREx(myNumClass, CRObject.Power, this, _pPower).SelfSimplify();
  }

  CRObject Ln() throws CRException {
    return new CREx(myNumClass, CRObject.Ln, this).SelfSimplify();
  }

  CRObject Exp() throws CRException {
    return new CREx(myNumClass, CRObject.Exp, this).SelfSimplify();
  }

  CRObject Trig(int arg) throws CRException {
    if(arg == CRObject.Sin) {
      return new CREx(myNumClass, CRObject.Sin, this).SelfSimplify();
    }
    if(arg == CRObject.Cos) {
      return new CREx(myNumClass, CRObject.Cos, this).SelfSimplify();
    }
    if(arg == CRObject.Tg) {
      return new CREx(myNumClass, CRObject.Tg, this).SelfSimplify();
    }
    if(arg == CRObject.Ctg) {
      return new CREx(myNumClass, CRObject.Ctg, this).SelfSimplify();
    }
    throw new CRException("CRTrig.Trig(): unknown operation");
  }

  boolean isNotNumber() {
    return true;
  }

  void Shift(int _iVarIndex) {
    CRNum r1, r2, r3, r4, Z;
    int t = iLength / 2;

    if(iVarIndex > _iVarIndex) {
      for(int i = 0; i < iLength; i++) {
        if(bNotNumber[i]) {
          rOperands[i].Shift(_iVarIndex);
          dFastValues[i] = rOperands[i].ValueOf();
        }
      }
    } else
    if(iVarIndex == _iVarIndex) {
      for(int i = 0; i < t - 1; i++) {
        r1 = dFastValues[i].multiply(dFastValues[i + t + 1]);
        r2 = dFastValues[i + t].multiply(dFastValues[i + 1]);
        Z = r1.add(r2);
        r3 = dFastValues[i + t].multiply(dFastValues[i + t + 1]);
        r4 = dFastValues[i].multiply(dFastValues[i + 1]);
        dFastValues[i + t] = r3.subtract(r4);
        dFastValues[i] = Z;
      }
    }
  }

  CRNum ValueOf() {
    switch(type) {
      case CRObject.Sin:
        return dFastValues[0];
      case CRObject.Cos:
        return dFastValues[iLength / 2];
      case CRObject.Tg:
        return dFastValues[0].divide(dFastValues[iLength / 2]);
      case CRObject.Ctg:
        return dFastValues[iLength / 2].divide(dFastValues[0]);
      default:
        return ZERO;
    }
  }

  public String toString() {
    return "CRTrig" + type + super.toString();
  }

  CRNum Init() {
    super.Init();
    return ValueOf();
  }

  CRObject SelfSimplify() {
    CRObject res;

    if((rOperands[0] instanceof CRNumber)
       && (rOperands[0].ValueOf().compareTo(ZERO) == 0)
       && (rOperands[iLength / 2] instanceof CRNumber)
       && (rOperands[iLength / 2].ValueOf().compareTo(ZERO) == 0)) {
      res = new CRNumber(myNumClass, ZERO);
    } else {
      res = this;

    }
    return res;
  }
}
