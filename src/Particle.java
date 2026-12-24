import colorramp.ColorRamp;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Random;

public class Particle {

    private static int NB_PARTICLES_CREATED = 0;
    protected int id;

    public static double defaultRadius = 0.5;

    private Vecteur position;
    private boolean movementAllowed; // True for most particles, false for particles that make a rectangle.
    private Vecteur speed, vAvg; // Current and average speed
//    private ArrayList<Vecteur> speedList; // Last known speeds
//    private ArrayList<Vecteur> positionList; // Last known positions
    private int nbPrevPos;
    private boolean selected;
    private double radius, radiusMin, radiusMax;
    private double dRadius;
    private double viscosity = -5;
    private double mass, density, pressure;
    private double volume;
    private double pressureCst, refDensity; // Pressure is computed as pressureCst * (density - refDensity);
    private Vecteur force; // The force applied on this particle by others
    private int numLine, numColumn; // Position in the grid. //TODO: this info may have to exist only in the terrain.
    private int red, green, blue, alpha; // Values used to compute the color
    private Color color;
//    private ArrayList<PointCouleur> coloredPointList;
    private ColorRamp ramp;

    private static int nbParticlesCreated = 0;
    private int serialNumber;

    private int nMoy; // The average speed is computed using that many steps.

    private int requestedNeighbors; // The size of this particle must adapt to have approximately that many neighbors.
    private int nbNeighbors; // The amount of neighbors that this particle currently interacts with.

    private boolean isCollidingWithRectangle;

    private ArrayList<Particle> neighborList;

    // Chemical reactions
    private String type;
    private static ReactionController reacCtrl = new ReactionController();

    // Boids
    private double repulsionRadius = 0.1;
    private double orientationRadius = 0.3;
    private double attractionRadius = 0.5;
    private Color repulsionColor = new Color(100, 0, 0);
    private Color orientationColor = new Color(255, 0, 0);
    private Color attractionColor = new Color(255, 100, 100);

    public Particle(double xParam, double yParam, double rayonParam, int numLigneParam, int numColonneParam, String newType) {

        this.id = NB_PARTICLES_CREATED;
        System.out.println("Particle ID: " + id);
        NB_PARTICLES_CREATED++;
        System.out.println("p coords: " + xParam + ", " + yParam + "; radius: " + rayonParam);

        this.position = new Vecteur(xParam, yParam);
        this.speed = new Vecteur();
        this.vAvg = new Vecteur();
        this.force = new Vecteur();

        setType(newType);
//        this.setColorScale();

        this.radius = rayonParam;
        this.dRadius = 1.1;
        this.radiusMax = 1 * radius;
        this.radiusMin = 1 * radius;
        this.numLine = numLigneParam;
        this.numColumn = numColonneParam;
        this.pressureCst = 1;
        this.refDensity = 0.4;
        this.volume = 0;
        this.mass = 1.333;
        this.serialNumber = Particle.nbParticlesCreated;
        Particle.nbParticlesCreated++;
//        this.speedList = new ArrayList<>();
//        this.nMoy = 10;
//        for (int i = 0; i < nMoy; i++) {
//            this.speedList.add(new Vecteur());
//        }
//        this.positionList = new ArrayList<>();
//        this.nbPrevPos = 0;
//        for (int i = 0; i < nbPrevPos; i++) {
//            this.positionList.add(new Vecteur(this.position));
//        }
        this.selected = false;
//        this.setColorScale();
        this.requestedNeighbors = 2;

        this.isCollidingWithRectangle = false;
        this.movementAllowed = true;

        this.neighborList = new ArrayList<>();

        ramp = new ColorRamp();
        ramp.addValue(0, Color.black);
        ramp.addValue(1, Color.red);
        ramp.addValue(2, Color.blue);
        ramp.addValue(3, Color.green);
        ramp.addValue(4, Color.yellow);
    }

    public Particle(double xParam, double yParam, double rayonParam, int numLigneParam, int numColonneParam) {
        this(xParam, yParam, rayonParam, numLigneParam, numColonneParam, "typeA");
    }

//    public Particle(double xParam, double yParam, double rayonParam, double densiteParam, int numLigneParam, int numColonneParam) {
//        this(xParam, yParam, rayonParam, numLigneParam, numColonneParam);
//        // The mass is set so that the density is correct.
//        this.mass = this.radius * this.radius * densiteParam;
//    }
    public Particle clone() {
//        return new Particle(this.position.getX(), this.position.getY(), this.radius,
//                this.density, this.numLine, this.numColumn);
        Particle clone = new Particle(this.getX(), this.getY(), this.radius, numLine, numColumn);
        return clone;
    }

    public void setColor(Color c) {
        this.color = c.darker();
    }

    public void setSelected(boolean param) {
        this.selected = param;
    }

    public boolean isSelected() {
        return this.selected;
    }

    public double getX() {
        return this.position.getX();
    }

    public double getY() {
        return this.position.getY();
    }

    public void setX(double x) {
        this.position.setX(x);
    }

    public void setY(double y) {
        this.position.setY(y);
    }

    public double getVx() {
        return this.speed.getX();
    }

    public double getVy() {
        return this.speed.getY();
    }

    public void setVx(double vx) {
        this.speed.setX(vx);
    }

    public void setVy(double vy) {
        this.speed.setY(vy);
    }

    public void setSpeed(Vecteur v) {
        this.speed = v.clone();
    }

    public void increaseVx(double dvx) {
        this.speed.setX(this.getVx() + dvx);
    }

    public void increaseVy(double dvy) {
        this.speed.setY(this.getVy() + dvy);
    }

    public double getKineticEnergy() { // Ec=(1/2)m*v2
        double v = this.speed.norme();
        double ke = 0.5 * this.mass * v * v;
        return ke;
    }

    public double getPotentialEnergy(double g) { // Ec=m*g*y
        double pE = this.mass * g * this.position.getY();
        return pE;
    }

    public int getLineNum() {
        return this.numLine;
    }

    public int getColomnNum() {
        return this.numColumn;
    }

    public void setLineNum(int n) {
        this.numLine = n;
    }

    public void setColumnNum(int n) {
        this.numColumn = n;
    }

    public void setNbNeighbors(int currentNb) {
        this.nbNeighbors = currentNb;
    }

    public int getNbNeighbors() {
        return this.nbNeighbors;
    }

    public void incrementNbNeighbors() {
        this.nbNeighbors++;
    }

    /**
     * Adapt the radius so that the amount of neighbors gets closer to the
     * requested amount.
     */
    public void updateRadius() {
        double fact = 1.05;
        if (this.radius < this.radiusMax) {
            if (this.nbNeighbors < this.requestedNeighbors / fact) {
                this.radius = this.radius * fact;
                this.mass *= fact * fact;
            }
        }
        if (this.radius > this.radiusMin) {
            if (this.nbNeighbors > this.requestedNeighbors * fact) {
                this.radius = this.radius / fact;
                this.mass /= fact * fact;
            }
        }
        this.density = this.mass / (this.radius * this.radius);
    }

    /**
     * Take into account another particle for the computation of the density.
     */
    public void increaseDensity(Particle p) {
        double distance = this.getDistance(p);
        double k = Kernel.w(distance, this.radius);
        this.density = this.density + p.mass * k;
    }

    public double getDensity() {
        return this.density;
    }

    /**
     * Compute the pressure.
     */
    public void computePressure() {
        this.pressure = this.density - refDensity;
//        this.pressure = this.pressureCst * (Math.pow(this.density / this.refDensity, 7) - 1);
//        this.pressure = this.pressureCst * this.density;
//        System.out.println("        Particle " + id + " density: " + density);
    }

    public double getPressure() {
        return this.pressure;
    }

    /**
     * Get the distance to another particle.
     */
    public double getDistance(Particle p) {
        double dx = p.getX() - this.getX();
        double dy = p.getY() - this.getY();
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Squared distance to another particle.
     */
    public double distanceAuCarre(Particle p) {
        return (this.getX() - p.getX()) * (this.getX() - p.getX()) + (this.getY() - p.getY()) * (this.getY() - p.getY());
    }

    /**
     * Select the particle if and only if it is located in the specified
     * rectangle.
     */
    public void select(double yH, double yB, double xG, double xD) {
        this.selected = (this.getX() > xG && this.getX() < xD && this.getY() > yB && this.getY() < yH);
    }

    public void resetDensityAndForces() {
        this.density = 0;
        this.force = new Vecteur();
        this.resetNeighbors();
    }

    private void resetNeighbors() {
        neighborList.clear();
    }

    private void addNeighbor(Particle p) {
        if (!neighborList.contains(p)) {
            neighborList.add(p);
        }
    }

    /**
     * Graphically display the speed.
     */
    public void displaySpeed(Graphics g, double x0, double y0, double zoom, int panelHeight, double k, String vInst) {
        // The Graphics2d is used to display bold lines.
        Graphics2D g2 = (Graphics2D) g;

        // Coordinates are expressed in the referential of the panel.
        int xApp = (int) (this.getX() * zoom + x0);
        int yApp = (int) (panelHeight - (this.getY() * zoom + y0));

        double vx, vy;

        int xAppEnd;
        int yAppEnd;

        if (vInst != "_") {
            if (vInst == "vInst") {
                vx = this.speed.getX();
                vy = this.speed.getY();
            } else if (vInst == "vMoy") {
                this.computeAverageSpeed();
                vx = this.vAvg.getX();
                vy = this.vAvg.getY();
            } else {
                vx = 0;
                vy = 0;
            }

            g2.setColor(Color.blue);
            if (this.selected) {
                g2.setStroke(new BasicStroke(3));
            }
            xAppEnd = (int) (xApp + k * zoom * vx);
            yAppEnd = (int) (yApp - k * zoom * vy);
            g2.drawLine(xApp, yApp, xAppEnd, yAppEnd);
            // Reset the stroke to a normal (not bold) one.
            g2.setStroke(new BasicStroke(1));
        }
    }

    public void paint(Graphics g, double x0, double y0, double zoom, int panelHeight) {

        // Coordinates are expressed in the referential of the panel.
        int xApp = (int) (this.getX() * zoom + x0);
        int yApp = (int) (panelHeight - (this.getY() * zoom + y0));
        int apparentRadius = (int) (this.radius * zoom);

//        // The disk that represents the particle.
        this.computeColor();
        g.setColor(this.color);
        // Color for the central dot and the border
        if (this.selected) {
            g.setColor(Color.blue);
        } else {
            g.setColor(this.color);
        }

        if (World.currentBehavior == World.Behavior.BOIDS) {

            // Display the three disks
            // Attraction area
            g.setColor(attractionColor);
            int diskRadius = (int) (attractionRadius * zoom);
            g.drawOval(xApp - diskRadius, yApp - diskRadius, 2 * diskRadius, 2 * diskRadius);
            // Orientation area
            g.setColor(orientationColor);
            diskRadius = (int) (orientationRadius * zoom);
            g.drawOval(xApp - diskRadius, yApp - diskRadius, 2 * diskRadius, 2 * diskRadius);
            // Repulsion area
            g.setColor(repulsionColor);
            diskRadius = (int) (repulsionRadius * zoom);
            g.drawOval(xApp - diskRadius, yApp - diskRadius, 2 * diskRadius, 2 * diskRadius);

            // Display center
            int centerRadius = Math.min(5, (int) (repulsionRadius * zoom / 5));
            g.fillOval(xApp - centerRadius, yApp - centerRadius, 2 * centerRadius, 2 * centerRadius); // central dot

            this.displayForce(g, x0, y0, zoom, panelHeight);

        } else {
            // Display center; disk must be at least 3 pixels in diameter.
            int centerRadius = Math.max(3, Math.min(5, (int) (repulsionRadius * zoom / 5)));
            g.fillOval(xApp - centerRadius, yApp - centerRadius, 2 * centerRadius, 2 * centerRadius); // central dot
            g.setColor(new Color(255, 0, 0, 128));
            g.drawOval(xApp - apparentRadius, yApp - apparentRadius, 2 * apparentRadius, 2 * apparentRadius);

            this.displayPreviousPositions(g, x0, y0, zoom, panelHeight);
            this.displayForce(g, x0, y0, zoom, panelHeight);
//            this.displaySpeed(g, x0, y0, zoom, panelHeight, 1.0, "v");
        }

        String s = ("V = " + this.speed).substring(0, 12) + (", F = " + this.force).substring(0, 12);
        g.setColor(Color.black);
        g.drawString(s, xApp + 15, yApp - 15);
    }

    public void displayNeighbors(Graphics g, double x0, double y0, double zoom, int panelHeight) {
//        System.out.println("Painting " + neighborList.size() + " neighbors");
        // Coordinates are expressed in the referential of the panel.
        int xApp0 = (int) (this.getX() * zoom + x0);
        int yApp0 = (int) (panelHeight - (this.getY() * zoom + y0));
        int xApp1, yApp1;

        for (Particle p : this.neighborList) {
            xApp1 = (int) (p.getX() * zoom + x0);
            yApp1 = (int) (panelHeight - (p.getY() * zoom + y0));
            g.drawLine(xApp0, yApp0, xApp1, yApp1);
        }
    }

    public void displayForce(Graphics g, double x0, double y0, double zoom, int panelHeight) {

        double scale = 0.02 * zoom;

        int xApp = (int) (this.getX() * zoom + x0);
        int yApp = (int) (panelHeight - (this.getY() * zoom + y0));
        int dxApp = (int) (scale * this.force.getX());
        int dyApp = (int) (scale * this.force.getY());
//        System.out.println("Particle " + this.id + ", force is " + force.norme());
        g.setColor(Color.ORANGE);
        g.drawLine(xApp, yApp, xApp + dxApp, yApp - dyApp);
    }

    public void displayForces(Graphics g, double x0, double y0, double zoom, int panelHeight, double k) {

        // The Graphics2d is used to display bold lines.
        Graphics2D g2 = (Graphics2D) g;

        // Coordinates are expressed in the referential of the panel.
        int xApp = (int) (this.getX() * zoom + x0);
        int yApp = (int) (panelHeight - (this.getY() * zoom + y0));
        int xAppEnd, yAppEnd;

        double fx = this.force.getX();
        double fy = this.force.getY();

        g2.setColor(Color.red);
        if (this.selected) {
            g2.setStroke(new BasicStroke(3));
        }
        xAppEnd = (int) (xApp + k * zoom * fx);
        yAppEnd = (int) (yApp - k * zoom * fy);
        g2.drawLine(xApp, yApp, xAppEnd, yAppEnd);
        // Reset the stroke to a normal (not bold) one.
        g2.setStroke(new BasicStroke(1));
    }

    public void displayPreviousPositions(Graphics g, double x0, double y0, double zoom, int panelHeight) {

//        g.setColor(Color.BLACK);
//        int apparentRadius = 1;
//        for (Vecteur v : this.positionList) {
//            int xApp = (int) (v.getX() * zoom + x0);
//            int yApp = (int) (panelHeight - (v.getY() * zoom + y0));
//            g.fillOval(xApp - apparentRadius, yApp - apparentRadius, 2 * apparentRadius + 1, 2 * apparentRadius + 1);
//        }
    }

    public String toString() {
        return "p{ n°" + this.serialNumber + "\n   x=" + this.getX() + ",\n   y=" + this.getY() + ",\n   densite=" + this.density + "\n   vx="
                + this.speed.getX() + "\n   vy=" + this.speed.getY() + "}";
    }

    /**
     * Compute the influence of uniform gravity on the speed of the particle.
     */
    public void computeGravityForce(double dt, double gravite) {

        this.force.increment(0, this.mass * gravite);
//        if (id == 0) {
//            System.out.println("Gravity on particle 0: " + this.mass * gravite);
//        }
    }

    /**
     * Compute the influence of the pressure to the force applied to this
     * particle.
     *
     */
    public void computePressureForce(Particle pj) {
        double dx = pj.getX() - this.getX();
        double dy = pj.getY() - this.getY();

        Vecteur grad = Kernel.gradW(dx, dy, defaultRadius);
//        System.out.println("Particle " + id);
//        System.out.println("Grad: " + grad);
//        System.out.println("Volume: " + this.volume + ", pj.volume: " + pj.volume
//                + ", pj.pressure: " + pj.pressure);
        Vecteur pressureForce = grad.mult((this.volume * pj.volume) * pj.pressure);
//        if (id == 0) {
//            System.out.println("Pressure force on particle 0: " + pressureForce.norme());
//        }
        this.force.increment(pressureForce);
//        System.out.println("Force: " + this.force);
    }

    /**
     * Compute the influence of the viscosity to the force applied to this
     * particle.
     *
     * @param other The particle that applies a viscosity on the current
     * particle.
     */
    public void computeViscosityForce(Particle other, double dt) {
        double dx = other.getX() - this.getX();
        double dy = other.getY() - this.getY();

        Vecteur relativeSpeed = other.speed.diff(this.speed);

        Vecteur viscForce = relativeSpeed.mult(-viscosity * dt);

        this.force.increment(viscForce);
        other.force.increment(viscForce.mult(-1));
//        double r = Math.sqrt(dx * dx + dy * dy);
//        double laplacian = Kernel.laplW(r, defaultRadius);
//
//        if (laplacian > 0) {
////            System.out.println("Particle.computeViscosityForce(): Laplacian("
////                    + r + ", " + defaultRadius + ") = " + laplacian);
//
//            this.addNeighbor(pj);
//            Vecteur viscForce = pj.speed.mult(-viscosity * this.mass * pj.volume * laplacian);
//
//            this.force.increment(viscForce);
//        } else {
////            System.out.println("Laplacian is zero");
//        }
    }

    public void resetSpeed() {
        this.speed = new Vecteur();
    }

    /**
     * Change the speed of the particle, depending on the force that is applied
     * to it (that force was already computed).
     *
     */
    public void updateSpeed(double dt) {

        // Special case for boids: prevent zero speed.
        if (World.currentBehavior == World.Behavior.BOIDS) {
            if (this.speed.norme() < 0.001) {

                double vx = new Random().nextDouble() - 0.5;
                double vy = new Random().nextDouble() - 0.5;
                this.speed = new Vecteur(vx, vy);
            }
        }

        // All cases:
        if (movementAllowed) {
            double dvx = dt * force.getX() / this.mass;
            double dvy = dt * force.getY() / this.mass;

            this.speed.increment(dvx, dvy);
        }
    }

    /**
     * Move the particle with respect to its current speed. Only a
     * free-moving
     * particle will actually move; a non-allowed one will not.
     */
    public void move(double dt) {
        if (this.isMovementAllowed()) {
//            System.out.println("move p" + this.id);
            this.position = new Vecteur(this.position.getX() + this.speed.getX() * dt, this.position.getY() + this.speed.getY() * dt);

//            // Update the list of the previous speeds.
//            this.speedList.remove(0);
//            this.speedList.add(this.speed.clone());
//
//            // Update the list of the previous positions.
//            if (this.nbPrevPos > 0) {
//                this.positionList.remove(0);
//                this.positionList.add(this.position.clone());
//            }
        }
    }

    /**
     * Arbitrarily move the particle (independently from its actual speed).
     */
    public void move(double dx, double dy) {
        this.position = this.position.sum(new Vecteur(dx, dy));
    }

    private void computeAverageSpeed() {
        double vx = 0;
        double vy = 0;
//        Vecteur v;
//        for (int i = 0; i < this.nMoy; i++) {
//            v = this.speedList.get(i);
//            vx = vx + v.getX();
//            vy = vy + v.getY();
//        }
//        if (this.vAvg == null) {
//            System.out.println("null tototototototo");
//        }
        this.vAvg.setX(vx / this.nMoy);
        this.vAvg.setY(vy / this.nMoy);
    }

    /**
     * Compute the color from the density. We use the color scale and
     * interpolate its values.
     */
    private void computeColor() {
        this.color = ramp.getValue(this.density);

//        this.red = 0;
//        this.green = 0;
//        this.blue = 0;
//
//        // Use a parameter of the particle to compute its color.
//        // Version 1: density
//        for (int i = 0; i < this.coloredPointList.size(); i++) {
//            this.incrementColor(this.coloredPointList.get(i).getColor(this.density));
//        }
//        this.applyColorCoefficientThreshold();
//
//        this.color = new Color(this.red, this.green, this.blue, this.alpha);
//        if (this.isCollidingWithRectangle) {
//            this.color = Color.red;
//        } else {
//            this.color = Color.blue;
//        }
    }

    /**
     * No color coefficient should excess 255 or be negative.
     */
    private void applyColorCoefficientThreshold() {

        this.red = Math.min(255, Math.max(0, this.red));
        this.green = Math.min(255, Math.max(0, this.green));
        this.blue = Math.min(255, Math.max(0, this.blue));
    }

    /**
     * Add another color to the previously computed one.
     */
    public void incrementColor(int rp, int gp, int bp) {
        this.red = this.red + rp;
        this.green = this.green + gp;
        this.blue = this.blue + bp;
    }

    /**
     * Add another color to the previously computed one.
     */
    private void incrementColor(Color c) {
        this.red += c.getRed();
        this.blue += c.getBlue();
        this.green += c.getGreen();
    }

    /**
     * Determine whether the particle contains a given point.
     */
    public boolean containsPoint(Vecteur p) {
        return this.position.diff(p).norme() < this.radius;
    }

    public void increaseRadius() {
        this.radius *= dRadius;
        this.mass *= dRadius * dRadius;
        System.out.println("r+");
    }

    public void decreaseRadius() {
        this.radius *= 1 / dRadius;
        this.mass *= 1 / (dRadius * dRadius);
    }

    public int getSerialNumber() {
        return this.serialNumber;
    }

    public void setFlagCollidingWithRectangle(boolean param) {
        this.isCollidingWithRectangle = param;
    }

    public boolean isCollidingWithRectangle() {
        return isCollidingWithRectangle;
    }

    /**
     * Know if a particle may or may not move.
     *
     * @return true is the particle is allowed to move, false otherwise.
     */
    public boolean isMovementAllowed() {
        return this.movementAllowed;
    }

    /**
     * Allow (or not) a particle to move.
     *
     * @param allowed
     */
    public void setMovementAllowed(boolean allowed) {
        this.movementAllowed = allowed;
    }

//    private void setColorScale() {
//        this.coloredPointList = new ArrayList<>();
//        switch (this.type) {
//            case "typeA":
//                this.coloredPointList.add(new PointCouleur(0, 1, 255, 0, 0));
//                this.coloredPointList.add(new PointCouleur(1, 1, 0, 0, 255));
//                break;
//            case "typeB":
//                this.coloredPointList.add(new PointCouleur(0, 1, 0, 255, 0));
//                this.coloredPointList.add(new PointCouleur(1, 1, 0, 128, 128));
//                break;
//            case "typeC":
//                this.coloredPointList.add(new PointCouleur(0, 1, 0, 0, 255));
//                this.coloredPointList.add(new PointCouleur(1, 1, 128, 128, 255));
//                break;
//            default:
//                this.coloredPointList.add(new PointCouleur(0, 1, 128, 128, 128));
//        }
//        this.alpha = 128;
//
//        this.coloredPointList.add(new PointCouleur(1, 1, 255, 0, 0)); // red
//        this.coloredPointList.add(new PointCouleur(2, 1, 255, 128, 0)); // orange
//        this.coloredPointList.add(new PointCouleur(3, 1, 255, 255, 0)); // yellow
//        this.coloredPointList.add(new PointCouleur(4, 1, 230, 230, 230)); // gray
//        this.coloredPointList.add(new PointCouleur(5, 1, 0, 255, 255)); // light blue
//        this.coloredPointList.add(new PointCouleur(6, 1, 255, 0, 255)); // violet
//        this.coloredPointList.add(new PointCouleur(7, 1, 0, 0, 0)); // black
//        this.coloredPointList.add(new PointCouleur(8, 1, 128, 128, 128)); // gray
//    }
    /**
     * If the other particle is of a given type (for the moment, the type is
     * defined via the radius), then the two particles change their nature.
     *
     * @param p
     */
    public void react(Particle p) {
        if (this.touches(p)) {
            reacCtrl.processReaction(this, p);
//            if (this.radius < 1 && p.radius < 1) {
//                // Both particles turn into gas with a much larger radius
//                this.radius = 1.0;
//                this.setColorScale();
//                p.radius = 1.0;
//                p.setColorScale();
//            }
        }
    }

    public String getType() {
        return this.type;
    }

    public void setType(String newType) {
        this.type = newType;
//        this.setColorScale();
        this.setSizeFromType();
    }

    public void setSizeFromType() {

        switch (type) {
        case "typeA":
            this.radius = 1;
            this.mass = 0.02;
            this.alpha = 100;
            break;
        case "typeB":
            this.radius = 1;
            this.mass = 0.02;
            this.alpha = 100;
            break;
        case "typeC":
            this.radius = 3;
            this.mass = 0.02;
            this.alpha = 100;
            break;
        default:
            this.radius = 13;
            this.mass = 0.05;
            this.alpha = 50;
        }
    }

    /**
     * Return true when the two particles are in contact
     *
     * @param p
     * @return
     */
    public boolean touches(Particle p) {
        return Math.sqrt(this.distanceAuCarre(p)) < this.radius + p.radius;
    }

    /**
     * Get the mass of the particle.
     *
     */
    public double getMass() {
        return this.mass;
    }

    /**
     * Set the mass of the particle.
     *
     */
    public void setMass(double newMass) {
        this.mass = newMass;
    }

    /**
     * Apply gravity to the speed of this particle. This changes the speeds of
     * both particles.
     *
     * @param other the second particle implicated in this gravitational
     * interaction.
     * @param dt period of time during which gravity pulls on the particles
     */
    public void pullWithGravity(Particle other, double dt) {

//        // Do not apply gravity when particles get too close
        double minDistanceSquared = 0.01;
        double distanceSquared = distanceAuCarre(other);
        double distance = Math.sqrt(distanceSquared);

        // Cap the force to a maximum value
        if (distanceSquared > minDistanceSquared) {
            distanceSquared = minDistanceSquared;
        }
        double gravityForce = World.universalGravityConstant * this.mass * other.mass / distanceSquared;

        // Unit vector
        double dx = (other.position.getX() - this.position.getX()) / distance;
        double dy = (other.position.getY() - this.position.getY()) / distance;

        // Force applied on this particle by other
        double dfX = gravityForce * dx;
        double dfY = gravityForce * dy;
        this.force.increment(dfX, dfY);
        other.force.increment(-dfX, -dfY);
//        System.out.println("pull");
//        System.out.println(this.id + " force: " + this.force);
//        System.out.println(other.id + " force: " + other.force);
//        }
    }

    /**
     * Set the volume of the particle.
     *
     * @param newVolume
     */
    public void setVolume(double newVolume) {
        this.volume = newVolume;
    }

    /**
     * Increase the volume.
     *
     * @param increment the amount by which the volume is increased.
     */
    public void increaseVolume(double increment) {
        volume += increment;
    }

    protected void computeBoidInfluence(Particle other) {
        if (this == other) {
            // Do not compute influence of the current particle on itself
            return;
        }

        double distance = this.getDistance(other);

        double dx = other.getX() - this.getX();
        double dy = other.getY() - this.getY();
        Vecteur unitVect = new Vecteur(dx, dy).normer();

        if (distance < repulsionRadius) {
            // The particles repel
            double repulsionFactor = 0.5;
            Vecteur dF = unitVect.mult(repulsionFactor);
            this.force.increment(dF.mult(-1));
        } else if (distance < orientationRadius) {
            // Speeds tend to align
            double mixFactor = 0.01; // 0: no mix, 1: perfect average instantly
            Vecteur newSpeedThis = this.speed.mult(1 - mixFactor).sum(other.speed.mult(mixFactor));

            this.setSpeed(newSpeedThis);

        } else if (distance < attractionRadius) {
            // Particles attract
            double attractionFactor = 9.5;
            Vecteur dF = unitVect.mult(attractionFactor);
            this.force.increment(dF);
        }
        // If too far away, no interaction happens.
    }

    void computeLennardJonesForce(Particle other) {

        if (this != other) {
//            System.out.println("Before: force is " + force);

            double distanceSquared = distanceAuCarre(other);
            double distance = Math.sqrt(distanceSquared);

            // Unit vector
            double dx = (other.position.getX() - this.position.getX()) / distance;
            double dy = (other.position.getY() - this.position.getY()) / distance;

            double r0 = 1;
            double rAB = distance;
            double x = rAB / r0;
            double ljConst = 0.1;
            double p12 = Math.pow(x, 12);
            double p4 = Math.pow(x, 4);
            double lJForce = ljConst * (p12 - p4);
//            System.out.println("rAB: " + rAB + ", x: " + x + ", p12: " + p12 + ", p4: " + p4 + ", ljForce: " + lJForce);

            // Force applied on this particle by other
            double dfX = lJForce * dx;
            double dfY = lJForce * dy;
            this.force.increment(dfX, dfY);
//            System.out.println("After : force is " + force);
//            System.out.println("-------------------------------------------------");
        }
    }

    void computeCustomForce(Particle other) {

        if (this != other) {

            double distanceSquared = distanceAuCarre(other);
            double distance = Math.sqrt(distanceSquared);

            // Unit vector
            double dx = (other.position.getX() - this.position.getX()) / distance;
            double dy = (other.position.getY() - this.position.getY()) / distance;

            double customForce = 0;

            double x = distance / radius;

            // Hyperbolic - cubic force
            // 0: infinite repulsion
            // x1: force is zero
            // x2: maximal attraction (aMax)
            // 1 and more: force is zero
            double x1 = 0.3;
            double x2 = 0.5;
            double aMax = 0.001;

            if (x < x1) {
                // Hyperbolic repulsion
                customForce = -x1 / x;
//                System.out.println("x < x1, customForce = " + customForce);
            } else if (x < x2) {
                // cubic attraction
                double xONE = (x1 - x2);
                double xTWO = xONE * xONE;
                double xTHREE = xONE * xTWO;

                double a = (2 * xONE * aMax - xTWO * (aMax - 1 / x1)) / (3 * xTWO * xTWO - 2 * xONE * xTHREE);
                double b = (3 * xTWO * aMax - xTHREE * (aMax - 1 / x1)) / (2 * xONE * xTHREE - 3 * xTWO * xTWO);
                double c = aMax;

                customForce = a * (x - x2) * (x - x2) * (x - x2) + b * (x - x2) * (x - x2) + c;
//                System.out.println("x1 < x < x2, customForce = " + customForce);

            } else if (x < 1) {
                customForce = 0;
//                System.out.println("x2 < x < 1, customForce = " + customForce);

            } else {
                // Force is zero
                customForce = 0;
//                System.out.println("1 < x, customForce = " + customForce);
            }

            // Linear force, leads to circles of particles.
//            // [0, x1]: force is repulsive
//            // x1: force is zero
//            // x2: force is max
//            // xR and more: force is zero
//            double x1 = 1;//0.3;
//            double x2 = 1;//0.5;
//            double xR = 1;
//            double a1 = 1; // intensity of max repulsion
//            double a0 = 0.5; // intensity of max attraction
//            if (x <= x1) {
//                customForce = a1 * x / x1 - a1;
//            } else if (x <= x2) {
//                customForce = a0 * (x - x1) / (x2 - x1);
//            } else if (x <= xR) {
//                customForce = a0 - a0 * (x - x2) / (xR - x2);
//            } else {
//                customForce = 0;
//            }
//            System.out.println("f = " + customForce);
            double dfX = customForce * dx;
            double dfY = customForce * dy;

            this.force.increment(dfX, dfY);
        }
    }

    /**
     * Change the speed of both particles involved in the collision.
     * This computation only takes place from the particle with the lowest id.
     *
     * @param other
     */
    public void computeCollision(Particle other) {
//        System.out.println(this.id + ".computeCollision(" + other.id + ");");
        if (other != this) {

            double distance = this.getDistance(other);
//            System.out.println("distance: " + distance + ", radii: " + this.radius + ", " + other.radius);

            if (distance < this.radius + other.radius) {

                Vecteur uy = this.position.diff(other.position).normer();
                Vecteur ux = new Vecteur(uy.getY(), -uy.getX());

//                double f0 = 1.0;
//                double d0 = distance / (this.radius + other.radius);
//                if (Math.abs(d0) < 1) {
//                    double forceFactor = f0 * (1 - d0);
//                    Vecteur collisionForce = uy.mult(forceFactor);
//                    this.force = this.force.sum(collisionForce);
//                    other.force = other.force.sum(collisionForce.mult(-1));
//                }
//                // Speed of the barycenter, in a global frame of reference
//                Vecteur vM = this.speed.sum(other.speed).mult(0.5);
//                // Speeds of the particles, in the local M reference
//                Vecteur vA = this.speed.diff(vM);
//                Vecteur vB = other.speed.diff(vM);
//                System.out.println("init  vA: " + vA + ", init  vB: " + vB);
//                this.setSpeed(vA);
//                other.setSpeed(vB);
//                if (vA.dot(vB) < 0) {
//                    // Particles moving toward each other
//                this.setSpeed(this.speed.mult(-1));
//                other.setSpeed(other.speed.mult(-1));
                // No reflection on axis ux :
//                Vecteur newVaX = ux.mult(vA.dot(ux));
                // Reflection on axis uy :
//                Vecteur newVaY = uy.mult(-vA.dot(uy));
//                Vecteur finalVa = newVaX.sum(newVaY);
//
                // No reflection on axis ux :
//                Vecteur newVbX = ux.mult(vB.dot(ux));
                // Reflection on axis uy :
//                Vecteur newVbY = uy.mult(-vB.dot(uy));
//                Vecteur finalVb = newVbX.sum(newVbY);
//
//                Vecteur newVaX = ux.mult(vA.dot(ux));
//                Vecteur newVbX = ux.mult(vB.dot(ux));
//                Vecteur newVaY = uy.mult(-vA.dot(uy));
//                Vecteur newVbY = uy.mult(-vB.dot(uy));
//                Vecteur finalVa = newVaX.sum(newVaY);
//                Vecteur finalVb = newVbX.sum(newVbY);
//
//                this.setSpeed(finalVa);
//                other.setSpeed(finalVb);
//                System.out.println("final vA: " + finalVa + ", final vB: " + finalVb);
//                }
            }
        }
    }
}
