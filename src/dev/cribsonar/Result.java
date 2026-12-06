package dev.cribsonar;
public class Result {
  public float[] wave; public double waveT0, fs; public double[] breaths;
  public double rateBreaths=Double.NaN, rateRhythm, rangeCm, breathDb, motionDb, lastBreathAgo, runSec, waveSd;
  public boolean signalOk; public double sinceValidBreath=Double.NaN;
  public boolean rhythmStrong; public double rhythmPeakiness, rateLow=Double.NaN, rateHigh=Double.NaN;
  public int state; public String reason=""; public double spikeRatio, hfRatio; public int micsUsed=1; public double micCorr=Double.NaN; public String micInfo="";
  public float[][] profile; // [cm, dB]
}
