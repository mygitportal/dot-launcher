package id.dot.launcher;

/** Damped spring from 0 to 1, sampled as an animation curve. Pure math, no Android dependencies. */
final class SpringCurve {
    private final double damping,omega,damped,velocity;
    private final long durationMs;
    /** damping below 1 overshoots slightly; velocity is the gesture speed in "full distances per second". */
    SpringCurve(float damping,float stiffness,float velocity){
        this.damping=Math.max(.3f,Math.min(.99f,damping));
        this.omega=Math.sqrt(Math.max(1f,stiffness));
        this.damped=omega*Math.sqrt(1-this.damping*this.damping);
        this.velocity=Math.max(0f,Math.min(12f,velocity));
        // Time for the decaying envelope to fall below 0.2% of the travel.
        this.durationMs=Math.max(150,Math.min(600,Math.round(1000*Math.log(500)/(this.damping*omega))));
    }
    long durationMs(){return durationMs;}
    float at(double seconds){
        double decay=Math.exp(-damping*omega*seconds);
        return (float)(1-decay*(Math.cos(damped*seconds)+(damping*omega-velocity)/damped*Math.sin(damped*seconds)));
    }
    float interpolate(float fraction){return fraction>=1f?1f:fraction<=0f?0f:at(fraction*durationMs/1000.0);}
}
