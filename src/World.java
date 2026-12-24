import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.concurrent.Semaphore;

/**
 * The terrain contains all moving particles and all objects that interact with
 * them.
 */
public class World {

    public static enum Behavior {
        SPH,
        RIGID,
        BOIDS
    };
    public static Behavior currentBehavior = Behavior.SPH;

    // The terrain is divided in squares.
    private ArrayList<ArrayList<Square>> tab;
    private ArrayList<Particle> transferList;
    private int nbLines, nbColumns;
    private double xMin, xMax, yMin, yMax;
    private double elemSize;
    private double defaultRadius;

    // Elasticity of the outer boundaries of the terrain
    private double boundaryElasticity = 0.01;

    public static double universalGravityConstant = 1; // Universal constant of gravity

    // The objects that interact with the particles.
    private ArrayList<Rectangle> rectangleList;

    // Coordinates of the points of mouse click and mouse release.
    private double xClick, yClick, xRelease, yRelease, xMouse, yMouse;
    private double xRightClick, yRightClick;

    // This flag is set when a rectangle is being drawn.
    private boolean rectangleBeingDrawn;

    // Amount of CTRL keys being pressed.
    private int nbCTRLPressed;

    // Density of particles; used to create random particles.
    private int particleDensity = 5;

    // Radius of the particles.
    private double radius = 1.0;

    private double gravitySave = -1.0;
    private double gravity;

    private boolean selfGravityActive;

    private boolean mustReact;

    // Initial values of the sources and holes at their creation.
    private double sourceOutflow;
    private double holeInflow;
    private String nextSourcesType;

    // Possible values: "vInst", "vMoy", "_", to display the current speed, the average speed, or nothing at all.
    private String instantSpeedDisplay;

    private boolean selectionBeingMoved;

    // Flag that indicates that the simulation is running.
    private boolean isRunning;

    // This tool is used to prevent two concurrent modifications of the data,
    // as well as a display during a modification.
    private Semaphore sem;

    private int step;

    public World(int nbLines, int nbColumns, double elemSize) {

        this.nbLines = nbLines;
        this.nbColumns = nbColumns;

        this.tab = new ArrayList<>();
        for (int i = 0; i < this.nbLines; i++) {

            ArrayList<Square> line = new ArrayList<>();
            this.tab.add(line);

            double yC = (this.nbLines / 2 - i) * elemSize;
            for (int j = 0; j < this.nbColumns; j++) {
                double xC = (j - this.nbColumns / 2) * elemSize;
                line.add(new Square(xC, yC, elemSize, boundaryElasticity, i, j));
            }
        }

        // Choose the neighbors that the current square will know and interact with:
        // The dependancies are:
        // south-west; south; south-east; east.
        // The neighbors are:
        // north; south; east; west.
        for (int row = 0; row < this.tab.size(); row++) {
            for (int col = 0; col < this.tab.get(row).size(); col++) {
                Square c = this.getSquare(row, col);

                // itself
                c.setDependancy(this.getSquare(row, col));
                // E
                c.setDependancy(this.getSquare(row, col + 1));
                // SE
                c.setDependancy(this.getSquare(row + 1, col + 1));
                // S
                c.setDependancy(this.getSquare(row + 1, col));
                // SW
                c.setDependancy(this.getSquare(row + 1, col - 1));

//                // Dependancies. Each square has for dependencies the 8 squares arount it, as well as itself.
//                for (int iNeigh = row - 1; iNeigh <= row + 1; iNeigh++) {
//                    for (int jNeigh = col - 1; jNeigh <= col + 1; jNeigh++) {
//                        Square potentialDependency = this.getSquare(iNeigh, jNeigh);
//                        if (potentialDependency != null) {
//                            c.setDependancy(potentialDependency);
//                        }
//                    }
//                }
            }
        }
        this.xMin = this.getSquare(0, 0).getXMin();
        this.xMax = this.getSquare(0, this.nbColumns - 1).getXMax();
        this.yMin = this.getSquare(this.nbLines - 1, 0).getYMin();
        this.yMax = this.getSquare(0, 0).getYMax();
        this.elemSize = elemSize;
        this.defaultRadius = elemSize / 4;
        this.transferList = new ArrayList<>(0);
        this.rectangleList = new ArrayList<>(0);
        this.rectangleBeingDrawn = false;
        this.nbCTRLPressed = 0;
        this.gravity = 0;
        this.selfGravityActive = true;
        this.mustReact = false;
        this.instantSpeedDisplay = "v";
        this.selectionBeingMoved = false;
        this.isRunning = false;
        this.sem = new Semaphore(1);
        this.step = 0;
        this.nextSourcesType = "typeA";
    }

    /**
     * Place several rectangles in the form of a rocket engine bell.
     */
    private void createBellShape(double x0, double y0, double verticScale) {
        double fact = 0.2;
        double fact4 = 0.007;

        double xPrev = x0;
        double yPrev = y0;

        for (int i = 1; i < 5; i++) {
            double xNext = 2 * i;
            double yNext = verticScale * (-fact * xNext * xNext - fact4 * xNext * xNext * xNext * xNext + y0);

            double x = (xPrev + xNext) / 2;
            double y = (yPrev + yNext) / 2;

            double dx = xNext - xPrev;
            double dy = yNext - yPrev;

            double margin = 2;
            double width = Math.sqrt(dx * dx + dy * dy) + margin;
            double height = 1.0;

            double angle = Math.atan(dy / dx);
            System.out.println("dx = " + dx + ", dy = " + dy + ", angle = " + angle);

            double elasticity = 0;

            this.rectangleList.add(new Rectangle(x0 + x, y, width, height, elasticity, angle));
            this.rectangleList.add(new Rectangle(x0 - x, y, width, height, elasticity, -angle));
            xPrev = xNext;
            yPrev = yNext;
        }
        // Source
        double coefSource = 0.1;
        this.getSquare((int) (16 - y0 / (float) elemSize), (int) (8 + x0 / (float) elemSize))
                .setSource(coefSource);
    }

    /**
     * Build a reaction chamber linked to an engine bell.
     */
    public void createBell2(double x0, double y0, double scale) {

        this.getSquare(16, 8).setSource(1);

        double elasticity = 0;
        double angle;

        angle = 3.5 * Math.PI / 8;
        double length = 3 * scale;
        this.rectangleList.add(new Rectangle(x0, y0 * scale - 0.35, 0.3 * length, 0.2 * scale, elasticity, 0));
        this.rectangleList.add(new Rectangle(x0 + 0.6 * scale, y0 - 1.57 * scale, length, 0.2 * scale, elasticity, -angle));
        this.rectangleList.add(new Rectangle(-x0 - 0.6 * scale, y0 - 1.57 * scale, length, 0.2 * scale, elasticity, +angle));
        this.rectangleList.add(new Rectangle(x0 + 0.3 * scale, y0 - 0.2 * scale, 0.6 * scale, 0.2 * scale, elasticity, -angle / 2));
        this.rectangleList.add(new Rectangle(-x0 - 0.3 * scale, y0 - 0.2 * scale, 0.6 * scale, 0.2 * scale, elasticity, +angle / 2));

    }

    public void setRectanglesForTest() {

        double verticScale = 5.0;

        double x0 = verticScale * 0;
        double y0 = 0;
//        createBellShape(x0, y0, verticScale);
        createBell2(x0, y0, verticScale);

        // Well at the botton of the simulation
        for (int j = 0; j < this.nbColumns; j++) {
            Square s = this.getSquare(nbLines - 1, j);
            s.setHole(5);
        }
    }

    public void addSquare(Square c) {
        this.tab.get(c.getNumLine()).add(c.getNumColumn(), c);
    }

    // Set a given square at a given position: that replaces the previous square.
    public void setCarreau(Square sParam) {

        // Remove any potential double.
        for (int i = this.tab.size() - 1; i >= 0; i--) {
            ArrayList<Square> line = this.tab.get(i);
            for (int j = line.size() - 1; j >= 0; j--) {
                Square s = this.getSquare(i, j);
                if (s.getNumLine() == sParam.getNumLine() && s.getNumColumn() == sParam.getNumColumn()) {
                    // This is a double that must be replaced.
                    line.remove(j);
                }
            }
        }

        // The new square is added.
        this.addSquare(sParam);
    }

    /**
     * Get a square from its line and column numbers.
     */
    public Square getSquare(int numLine, int numColumn) {
        try {
            if (this.tab != null) {
                ArrayList<Square> line = this.tab.get(numLine);
                if (line != null) {
                    return line.get(numColumn);
                } else {
                    return null;
                }
            } else {
                return null;
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            return null;
        } catch (IndexOutOfBoundsException e) {
            return null;
        }
    }

    /**
     * Get the square that contains the specified coordinates.
     */
    public Square getSquareFromCoordinates(double x, double y) {
        int numLine = (int) ((this.yMax - y) / this.elemSize);
        int numColumn = (int) ((x - this.xMin) / this.elemSize);

        return this.getSquare(numLine, numColumn);
    }

    /**
     * Build the list of all the squares. Not to be used from outside
     * (probably).
     */
    private ArrayList<Square> getAllSquares() {
        ArrayList<Square> allSquares = new ArrayList<>();
        for (ArrayList<Square> line : tab) {
            allSquares.addAll(line);
        }
        return allSquares;
    }

    /**
     * Get the terrain width.
     */
    public double getWidth() {
        return this.xMax - this.xMin;
    }

    /**
     * Get the terrain height.
     */
    public double getHeight() {
        return this.yMax - this.yMin;
    }

    /**
     * Get the height/width ratio.
     */
    public double getRatio() {
        return (double) this.nbLines / (double) this.nbColumns;
    }

    /**
     * Get the min abscissa.
     */
    public double getXMin() {
        return this.xMin;
    }

    /**
     * Get the max abscissa.
     */
    public double getXMax() {
        return this.xMax;
    }

    /**
     * Get the min ordinate.
     */
    public double getYMin() {
        return this.yMin;
    }

    /**
     * Get the max ordinate.
     */
    public double getYMax() {
        return this.yMax;
    }

    /**
     * Get the amount of lines.
     */
    public int getNbLines() {
        return this.nbLines;
    }

    /**
     * Get the amount of columns.
     */
    public int getNbColumns() {
        return this.nbColumns;
    }

    /**
     * Get the elementary size.
     */
    public double getElemSize() {
        return this.elemSize;
    }

    /**
     * Switch between play and pause.
     */
    public void switchPlayPause() {
        this.isRunning = !this.isRunning;
    }

    /**
     * At each timer tick, compute one evolve step if the terrain is not on
     * pause.
     */
    public void evoluerAuto(double dt) {

        if (this.isRunning) {
            this.step(dt);
        }
    }

    /**
     * Execute one step of evolution, only if the terrain is not already on play
     * mode.
     */
    public void evoluerManuel(double dt) {
        if (!this.isRunning) {
            this.step(dt);
        }
    }

    /**
     * Compute one step of evolution.
     */
    protected synchronized void step(double dt) {
        this.step++;
        if (step % 100 == 0) {
            System.out.println("Step " + step);
        }
        try {
            sem.acquire();

            switch (currentBehavior) {
            case RIGID:

                for (Square s : getAllSquares()) {
                    s.razDensitiesAndForces();
                }

                computeGravityEffects(dt);
                computeCollisions();

                // Use current force to change particle speeds
                for (Square s : getAllSquares()) {
                    s.updateParticleSpeeds(dt);
                }
                for (Square s : getAllSquares()) {
                    s.moveParticles(dt, transferList);
                }
                break;
            case BOIDS:
                for (Square s : getAllSquares()) {
                    s.computeBoidSpeeds();
                }
                for (Square s : getAllSquares()) {
                    s.updateParticleSpeeds(dt);
                }
                for (Square s : getAllSquares()) {
                    s.moveParticles(dt, transferList);
                }

                break;
            case SPH:

                // Reset previous values
                for (ArrayList<Square> line : this.tab) {
                    for (Square s : line) {
                        s.razDensitiesAndForces();
                    }
                }

                computeGravityEffects(dt);

                // Update the speed of the particles
                for (ArrayList<Square> row : tab) {
                    for (Square s : row) {
                        s.updateParticleSpeeds(dt);
                    }
                }
//                // Move the particles at their current speed.
                for (ArrayList<Square> row : tab) {
                    for (Square s : row) {
                        s.moveParticles(dt, transferList);
                    }
                }

//                // Process sources and holes.
//                for (int i = 0; i < this.nbLines; i++) {
//                    for (int j = 0; j < this.nbColumns; j++) {
//                        this.getSquare(i, j).processSourcesAndHoles();
//                    }
//                }
//                // Density computation
//                for (int i = 0; i < this.nbLines; i++) {
//                    for (int j = 0; j < this.nbColumns; j++) {
//                        this.getSquare(i, j).computeDensities();
//                    }
//                }
//                // Pressure computation
//                for (int i = 0; i < this.nbLines; i++) {
//                    for (int j = 0; j < this.nbColumns; j++) {
//                        this.getSquare(i, j).computePressure();
//                    }
//                }
//
//                // Compute the volumes of the particles
//                for (int i = 0; i < this.nbLines; i++) {
//                    for (int j = 0; j < this.nbColumns; j++) {
//                        this.getSquare(i, j).computeVolumes();
//                    }
//                }
//
//                // Pressure forces computation
//                for (int i = 0; i < this.nbLines; i++) {
//                    for (int j = 0; j < this.nbColumns; j++) {
//                        this.getSquare(i, j).computePressureForce();
//                    }
//                }
//                // Lennard-Jones forces computation
//                for (int i = 0; i < this.nbLines; i++) {
//                    for (int j = 0; j < this.nbColumns; j++) {
//                        this.getSquare(i, j).computeCustomForce();
//                    }
//                }
//                // Viscosity forces computation
//                for (int i = 0; i < this.nbLines; i++) {
//                    for (int j = 0; j < this.nbColumns; j++) {
//                        this.getSquare(i, j).computeViscosityForce(dt);
//                    }
//                }
                break;
            default:
                break;
            }

            // Compute the interaction between the rectangles and the particles.
            computeRectangleParticleInteractions();

            // Replace in the proper square the particles that just left their previous square,
            // and bounce the speed of those that reach the terrain limits.
            while (!this.transferList.isEmpty()) {
                Particle p = this.transferList.remove(0);

                // Lower boundary
                if (p.getY() < this.yMin && p.getVy() <= 0) {
                    p.setVy(-p.getVy() * boundaryElasticity);
                    p.setY(this.yMin + (this.yMin - p.getY()));
                }

                // Upper boundary
                if (p.getY() > this.yMax && p.getVy() >= 0) {
                    p.setVy(-p.getVy() * boundaryElasticity);
                    p.setY(this.yMax + (this.yMax - p.getY()));
                }

                // Right boundary
                if (p.getX() > this.xMax && p.getVx() >= 0) {
                    p.setVx(-p.getVx() * boundaryElasticity);
                    p.setX(this.xMax + (this.xMax - p.getX()));
                }

                // Left boundary
                if (p.getX() < this.xMin && p.getVx() <= 0) {
                    p.setVx(-p.getVx() * boundaryElasticity);
                    p.setX(this.xMin + (this.xMin - p.getX()));
                }
                this.reinjectParticle(p, dt);
            }
        } catch (InterruptedException ex) {
            System.out.println("World.evolve: InterruptedException");
        }
        sem.release();
    }

    private void computeGravityEffects(double dt) {
        // Gravity forces apply through the whole space, when active.
//        System.out.println("computeGravityEffects, dt: " + dt + ", selfGravityActive: " + selfGravityActive);

        if (selfGravityActive) {
            applySelfGravity(dt);
        }

        // The uniform gravity pulls the particles down, only when active.
        if (this.gravity != 0) {
            for (int i = 0; i < this.nbLines; i++) {
                for (int j = 0; j < this.nbColumns; j++) {
                    this.getSquare(i, j).computeGravityForce(dt, this.gravity);
                }
            }
        }
    }

    /**
     * Replace a particle that left its square into the correct square.
     */
    private void reinjectParticle(Particle p, double dt) {
        boolean done = false;
        int i;
        int j;

//        double deltaSpeed = 0.1;
//        double speedDamping = 0.0;
        // Special case: particles that reach the outer limits of the terrain.
        if (p.getLineNum() < 0) {
            p.setLineNum(0);
        }
        if (p.getLineNum() == this.nbLines) {
            p.setLineNum(this.nbLines - 1);
        }
        if (p.getColomnNum() < 0) {
            p.setColumnNum(0);
        }
        if (p.getColomnNum() >= this.nbColumns) {
            p.setColumnNum(this.nbColumns - 1);
        }

        i = 0;
        while (!done && i < this.tab.size()) {
            ArrayList<Square> line = this.tab.get(i);
            j = 0;
            while (!done && j < line.size()) {
                // Test square (i, j) for compatibility.
                Square c = this.getSquare(i, j);
                if (c.getNumLine() == p.getLineNum() && c.getNumColumn() == p.getColomnNum()) {
                    // We found the correct square.
                    c.receiveParticle(p);
                    done = true;
                }
                j++;
            }
            i++;
        }
    }

    /**
     * Display the current selection rectangle.
     */
    private void displaySelectionRectangle(Graphics g, double x0, double y0, double zoom, int panelHeight) {

        // Coordinates of the rectangle in the referential of the terrain.
        double xLeft = Math.min(this.xMouse, this.xClick);
        double xRight = Math.max(this.xMouse, this.xClick);
        double yTop = Math.max(this.yMouse, this.yClick);
        double yBottom = Math.min(this.yMouse, this.yClick);

        // These values are converted to be expressed in the panel ref.
        /*
         * NB: int xApp=(int)(this.getX()*zoom+x0); int
         * yApp=(int)(hauteurPanneau - (this.getY()*zoom+y0));
         */
        int xLeftApp = (int) (xLeft * zoom + x0);
        int xRightApp = (int) (xRight * zoom + x0);
        int yTopApp = (int) (panelHeight - (yTop * zoom + y0));
        int yBottomApp = (int) (panelHeight - (yBottom * zoom + y0));

        // Actually display the rectangle
        g.setColor(Color.green);
        g.drawRect(xLeftApp, yTopApp, xRightApp - xLeftApp, yBottomApp - yTopApp);
    }

    /**
     * Display the terrain.
     */
    public void paint(Graphics g, double x0, double y0, double zoom, int panelHeight, int panelWidth) {

        try {
            // System.out.println("Display is trying to get the semaphore.");
            sem.acquire();
            // System.out.println(" Display got the semaphore.");

            // Display rectangles
            for (int i = 0; i < this.rectangleList.size(); i++) {
                this.rectangleList.get(i).display(g, x0, y0, zoom, panelHeight);
            }
            for (int i = 0; i < this.rectangleList.size(); i++) {
                this.rectangleList.get(i).displayBorders(g, x0, y0, zoom, panelHeight);
            }

            for (int i = 0; i < this.tab.size(); i++) {
                for (int j = 0; j < this.tab.get(i).size(); j++) {
                    this.getSquare(i, j).paintBackground(g, x0, y0, zoom, panelHeight, this.instantSpeedDisplay);
                }
            }
            for (int i = 0; i < this.tab.size(); i++) {
                for (int j = 0; j < this.tab.get(i).size(); j++) {
                    this.getSquare(i, j).paintParticles(g, x0, y0, zoom, panelHeight, this.instantSpeedDisplay);
                }
            }
            if (this.rectangleBeingDrawn) {
                this.displaySelectionRectangle(g, x0, y0, zoom, panelHeight);
            }
//            displayParticleLinks(g, x0, y0, zoom, panelHeight, panelWidth);

        } catch (InterruptedException ex) {
            System.out.println("Display threw an exception.");
        }
        g.setColor(Color.red);
        int originLength = 30;
        g.drawLine((int) x0, panelHeight - (int) y0, (int) x0 + originLength, panelHeight - ((int) y0));
        g.drawLine((int) x0, panelHeight - (int) y0, (int) x0, panelHeight - ((int) y0 + originLength));

        sem.release();

    }

    public void displayParticleLinks(Graphics g, double x0, double y0, double zoom, int panelHeight, int panelWidth) {
        g.setColor(Color.yellow);
        for (ArrayList<Square> list : tab) {
            for (Square s : list) {
                for (Particle p : s.particleList) {
                    p.displayNeighbors(g, x0, y0, zoom, panelHeight);
                }
            }
        }
    }

    /**
     * Action done when a left click occurs.
     */
    public void leftClickAction(double x, double y) {
        this.xClick = x;
        this.yClick = y;

        if (this.clickIsInSelection(x, y)) {
            System.out.println("Selection is being moved.");
            this.selectionBeingMoved = true;
        } else {
            this.rectangleBeingDrawn = true;
        }
    }

    /**
     * Action done when a right click occurs.
     */
    public void rightClicAction(double x, double y) {
        this.xRightClick = x;
        this.yRightClick = y;
    }

    /**
     * Action done when the left button is released.
     */
    public void leftReleaseAction(double x, double y, Tool tool) {
        this.xRelease = x;
        this.yRelease = y;

        if (this.selectionBeingMoved) {
            this.selectionBeingMoved = false;
        } else {
            this.rectangleBeingDrawn = false;

            if (tool != null) {
                switch (tool) {
                case PARTICLE_SELECTION:
                    this.selectParticles();
                    break;
                case PARTICLE_CREATION:
                    this.createParticles();
                    break;
                case FIXED_PARTICLE_CREATION:
                    this.createParticles(false);
                    break;
                case RECTANGLE:
                    this.createRectangle();
                    break;
                case RECTANGLE_SELECTION:
                    this.selectRectangles();
                    break;
                case WALL_SQUARE:
                    this.addWalls();
                    break;
                case SOURCE_SQUARE:
                    this.addSources(true);
                    break;
                case HOLE_SQUARE:
                    this.addSources(false);
                    break;
                case EMPTY_SQUARE:
                    this.addEmptySquares();
                    break;
                default:
                    break;
                }
            }
        }
    }

    /**
     * Update the mouse position, and change content accordingly.
     *
     */
    public void applyMouseMovement(double xParam, double yParam) {

        double dx = xParam - this.xMouse;
        double dy = yParam - this.yMouse;

        if (selectionBeingMoved) {
            for (int i = 0; i < this.tab.size(); i++) {
                for (int j = 0; j < this.tab.get(i).size(); j++) {
                    Square c = this.getSquare(i, j);
                    c.moveSelectedContent(dx, dy);
//                    c.cancelSpeedOfSelection();
                }
            }
            for (Rectangle r : rectangleList) {
                System.out.println("Moving selected rectangles");
                if (r.isSelected()) {
                    r.move(dx, dy);
                }
            }
        }

        this.xMouse = xParam;
        this.yMouse = yParam;
    }

    /**
     * Increase the amount of CTRL keys being pressed.
     */
    public void increaseNbCtrlPressed() {
        this.nbCTRLPressed++;
    }

    /**
     * Decrease the amount of CTRL keys being pressed.
     */
    public void decreaseNbCtrlPressed() {
        this.nbCTRLPressed--;
    }

    /**
     * Select all particles in this world.
     */
    public void selectEverything() {
        for (ArrayList<Square> list : this.tab) {
            for (Square s : list) {
                s.selectEverything();
            }
        }
    }

    /**
     * Sets to zero the speed of each particle.
     */
    public void blockSpeeds() {
        for (ArrayList<Square> list : this.tab) {
            for (Square s : list) {
                s.blockSpeeds();
            }
        }
    }

    /**
     * Set the speed of all selected particles.
     *
     */
    public void setSpeeds() {
        for (ArrayList<Square> list : this.tab) {
            for (Square s : list) {
                s.setSpeeds();
            }
        }
    }

    /**
     * Choose which particles must be selected by the selection rectangle.
     */
    private void selectParticles() {

        double xG = Math.min(xClick, xRelease);
        double xD = Math.max(xClick, xRelease);
        double yH = Math.max(yClick, yRelease);
        double yB = Math.min(yClick, yRelease);

        for (int i = 0; i < this.tab.size(); i++) {
            for (int j = 0; j < this.tab.get(i).size(); j++) {
                this.getSquare(i, j).selectParticles(yH, yB, xG, xD);
            }
        }
    }

    public void selectRectangles() {
        double xG = Math.min(xClick, xRelease);
        double xD = Math.max(xClick, xRelease);
        double yH = Math.max(yClick, yRelease);
        double yB = Math.min(yClick, yRelease);
        for (Rectangle r : rectangleList) {
            r.select(xG, xD, yB, yH);
        }
    }

    /**
     * Delete all selected elements.
     */
    public synchronized void deleteSelection() {
        try {
            sem.acquire();
            for (int i = 0; i < this.tab.size(); i++) {
                for (int j = 0; j < this.tab.get(i).size(); j++) {
                    this.getSquare(i, j).deleteSelection();
                }

            }

            // FIXME: TODO: delete the rectangles the proper way, this is too hacky.
            for (int i = rectangleList.size() - 1; i >= 0; i--) {
                Rectangle r = rectangleList.get(i);
                if (r.isSelected()) {
                    rectangleList.remove(r);
                }
            }

            sem.release();
        } catch (InterruptedException e) {
        }
    }

    /**
     * Create one particle at the given coordinates.
     *
     * @param x
     * @param y
     */
    public void createOneParticle(double x, double y, double vx, double vy) {
        Square target = this.getSquareFromCoordinates(x, y);
        if (target != null) {
            if (!nextSourcesType.equals("typeA")) {
                System.out.println("World.createOneParticle: type incorrect");
            }
//            if (currentBehavior.equals(Behavior.RIGID)) {
//                target.createParticle(x, y, vx, vy, elemSize / 2, nextSourcesType, true);
//            } else {
            target.createParticle(x, y, vx, vy, defaultRadius, nextSourcesType, true);
//            }

        } else {
            System.out.println("Error World.createOneParticle(x, y, vx, vy): square does not exist");
        }
    }

    /**
     * Add particles. If the click and release happen at the same place, add
     * only one particle; if a movement occurred, add particles in all the
     * specified area, with the correct density.
     */
    private void createParticles() {
        createParticles(true);
    }

    /**
     * Add particles. The particles will either be allowed to move following the
     * rules of physics, or not. Fixed particles will still interact with any
     * other particle, moving or not.
     *
     * @param moving
     */
    private void createParticles(boolean moving) {

        try {
            sem.acquire();

            double radius = defaultRadius;

            if (this.xClick == this.xRelease && this.yClick == this.yRelease) {
                System.out.println("World Creating single particle radius " + radius);
                Square target = this.getSquareFromCoordinates(this.xClick, this.yClick);
                if (target != null) {
                    target.createParticle(this.xClick, this.yClick, 0, 0, radius, nextSourcesType, moving);
                }
            } else {
                System.out.println("World Creating multiple particles");
                double dyClick = this.yMax - this.yClick;
                int numLigneClic = (int) (dyClick / this.elemSize);
                if (this.yClick > this.yMax) {
                    numLigneClic--;
                }
                double dxClick = xClick - this.xMin;
                int numColonneClic = (int) (dxClick / this.elemSize);
                if (this.xClick < this.xMin) {
                    numColonneClic--;
                }
                double dyRelease = this.yMax - this.yRelease;
                int numLigneDeclic = (int) (dyRelease / this.elemSize);
                if (this.yRelease > this.yMax) {
                    numLigneDeclic--;
                }
                double dxRelease = xRelease - this.xMin;
                int numColonneDeclic = (int) (dxRelease / this.elemSize);
                if (this.xRelease < this.xMin) {
                    numColonneDeclic--;
                }

                for (int i = Math.min(numLigneClic, numLigneDeclic) + 1; i < Math.max(numLigneClic, numLigneDeclic); i++) {
                    for (int j = Math.min(numColonneClic, numColonneDeclic) + 1; j < Math.max(numColonneClic, numColonneDeclic); j++) {

                        Square s = this.getSquare(i, j);
                        if (s != null) {
                            int nbParticles = 1;// (int)(0.1 * this.particleDensity * (int)s.getSurface());

                            s.createSeveralParticles(nbParticles, nextSourcesType, moving, radius);
                        }
                    }
                }
            }
            sem.release();
        } catch (InterruptedException e) {
            System.out.println("World.createParticles(): InterruptedException");
        }
    }

    /**
     * Set the outflow of all future new sources.
     */
    public void setSourceOutflow(double outflow) {
        this.sourceOutflow = outflow;
    }

    /**
     * Get the outflow of all future new sources.
     */
    public double getSourceOutflow() {
        return this.sourceOutflow;
    }

    public void setHoleInflow(double debit) {
        this.holeInflow = debit;
    }

    public double getHoleInflow() {
        return this.holeInflow;
    }

    /**
     * Replace each square contained in the selection area with: - a source
     * square if the flag is true; - a hole square if the flag is false.
     */
    private void addSources(boolean source) {

        double xG = Math.min(xClick, xRelease);
        double xD = Math.max(xClick, xRelease);
        double yH = Math.max(yClick, yRelease);
        double yB = Math.min(yClick, yRelease);

        for (int i = 0; i < this.tab.size(); i++) {
            for (int j = 0; j < this.tab.get(i).size(); j++) {
                Square s = this.getSquare(i, j);

                if (s.isIncludedInRectangle(xG, xD, yB, yH)) {
                    if (source) {
                        s.setSource(this.sourceOutflow);
                        s.setSourceType(nextSourcesType);
                    } else {
                        s.setHole(this.holeInflow);
                    }
                }
            }
        }
    }

    /**
     * Replace with a wall all squares contained in the selection area. If only
     * one point was clicked, replace with a wall only the square containing
     * that point.
     */
    private void addWalls() {

        double xG = Math.min(xClick, xRelease);
        double xD = Math.max(xClick, xRelease);
        double yH = Math.max(yClick, yRelease);
        double yB = Math.min(yClick, yRelease);

        // Find the click/release squares.
        Square upLeft = this.getSquareFromCoordinates(xG, yH);
        Square lowRight = this.getSquareFromCoordinates(xD, yB);

        try {
            if (upLeft == lowRight) {
                upLeft.setWall();
            } else {
                for (int i = 0; i < this.tab.size(); i++) {
                    for (int j = 0; j < this.tab.get(i).size(); j++) {
                        Square s = this.getSquare(i, j);

                        if (s.isIncludedInRectangle(xG, xD, yB, yH)) {
                            s.setWall();
                        }
                    }
                }
            }
        } catch (NullPointerException e) {
            // Do nothing
        }
    }

    /**
     * Remove the source or hole attributes.
     */
    private void addEmptySquares() {

        double xG = Math.min(xClick, xRelease);
        double xD = Math.max(xClick, xRelease);
        double yH = Math.max(yClick, yRelease);
        double yB = Math.min(yClick, yRelease);

        for (int i = 0; i < this.tab.size(); i++) {
            for (int j = 0; j < this.tab.get(i).size(); j++) {
                Square c = this.getSquare(i, j);

                if (c.isIncludedInRectangle(xG, xD, yB, yH)) {
                    c.setEmpty();
                }
            }
        }
    }

    /**
     * Replace a square with a hole.
     */
    private void addHole() {

        double xG = Math.min(xClick, xRelease);
        double xD = Math.max(xClick, xRelease);
        double yH = Math.max(yClick, yRelease);
        double yB = Math.min(yClick, yRelease);

        for (int i = 0; i < this.tab.size(); i++) {
            for (int j = 0; j < this.tab.get(i).size(); j++) {

                Square c = this.getSquare(i, j);

                if (c.isIncludedInRectangle(xG, xD, yB, yH)) {
                    int nbPartDeletedPerFrame = 1;
                    c.setHole(nbPartDeletedPerFrame);
                }
            }
        }
    }

    /**
     * Replace the existing square with an empty one.
     */
    private void addEmptySquare() {

        double xG = Math.min(xClick, xRelease);
        double xD = Math.max(xClick, xRelease);
        double yH = Math.max(yClick, yRelease);
        double yB = Math.min(yClick, yRelease);

        for (int i = 0; i < this.tab.size(); i++) {
            for (int j = 0; j < this.tab.get(i).size(); j++) {

                Square c = this.getSquare(i, j);

                if (c.isIncludedInRectangle(xG, xD, yB, yH)) {
                    if (c.isSource() || c.isHole()) {
                        // The square is not a source anymore
                        c.setSource(0);
                        // The square is not a hole anymore
                        c.setHole(0);
                    }
                }
            }
        }
    }

    /**
     * Get the total kinetic energy of the particles.
     */
    private double getKineticEnergy() {
        double e = 0;
        for (int i = 0; i < this.nbLines; i++) {
            for (int j = 0; j < this.nbColumns; j++) {
                Square s = this.getSquare(i, j);
                e = e + s.getKineticEnergy();
            }
        }
        return e;
    }

    private double getPotentialEnergy(double g) {
        double e = 0;
        for (int i = 0; i < this.nbLines; i++) {
            for (int j = 0; j < this.nbColumns; j++) {
                Square c = this.getSquare(i, j);
                e = e + c.getPotentialEnergy(g);
            }
        }
        return e;
    }

    public void toggleUniformGravity() {
        if (this.gravity == 0) {
            this.gravity = this.gravitySave;
            System.out.println("Terrain: gravity field ON");
        } else {
            this.gravity = 0;
            System.out.println("Terrain: gravity field OFF");
        }
    }

    public boolean isUniformGravityActive() {
        return gravity != 0;
    }

    public void toggleSelfGravity() {
        selfGravityActive = !selfGravityActive;
        if (this.selfGravityActive) {
            System.out.println("Terrain: self gravity ON");
        } else {
            System.out.println("Terrain: self gravity OFF");
        }
    }

    public boolean isSelfGravityActive() {
        return selfGravityActive;
    }

    /**
     * Toggle the speed display mode: instant speed, mean speed, no display.
     */
    public void changerChoixVitesses(String vInst) {

        this.instantSpeedDisplay = vInst;
    }

    /**
     * Determine whether or not the user clicked on a selected element (particle
     * or rectangle).
     */
    private boolean clickIsInSelection(double x, double y) {
        boolean res = false;
        int i = 0;
        int j;

        // Test particles
        while (res == false && i < this.tab.size()) {
            ArrayList<Square> line = this.tab.get(i);
            j = 0;
            while (res == false && j < line.size()) {
                res = line.get(j).pointAppartientASelection(x, y);
                j++;
            }
            i++;
        }

        // Test rectangles
        for (Rectangle rect : rectangleList) {
            if (rect.isSelected()) {
                if (rect.containsPoint(x, y)) {
                    res = true;
                    System.out.println("Click is in selected rectangle");
                }
            }
        }

        return res;
    }

    private void createRectangle() {
        if (this.rectangleList == null) {
            this.rectangleList = new ArrayList<Rectangle>();
        }
        double width = Math.abs(xClick - xRelease);
        double height = Math.abs(yClick - yRelease);
        double xCenter = (xClick + xRelease) / 2;
        double yCenter = (yClick + yRelease) / 2;
        Rectangle newRect = new Rectangle(xCenter, yCenter, width, height, boundaryElasticity);
        this.rectangleList.add(newRect);
//        // Add the particles of this rectangle to the squares of this world.
//        for(Particle p : newRect.getParticleList()){
//            Square target = this.getSquareFromCoordinates(p.getX(), p.getY());
//            if(target != null){
//                target.receiveParticle(p);
//            }
//        }
    }

    public void increaseParticleRadii() {
        for (ArrayList<Square> list : tab) {
            for (Square s : list) {
                System.out.println("world r+");
                s.increaseParticleRadii();
            }
        }
    }

    public void decreaseParticleRadii() {
        for (ArrayList<Square> list : tab) {
            for (Square s : list) {
                s.decreaseParticleRadii();
            }
        }
    }

    public void rotateSelectedRectangles(double dAngle) {
        for (Rectangle r : this.rectangleList) {
            if (r.isSelected()) {
                r.rotate(dAngle);
            }
        }
    }

    public void printRectangleList() {
        for (Rectangle r : this.rectangleList) {
            System.out.println(r.toString());
        }
    }

    public int getNbParticles() {
        int res = 0;
        for (ArrayList<Square> list : this.tab) {
            for (Square s : list) {
                res += s.getNbParticules();
            }
        }
        return res;
    }

    void duplicateSelected() {

        for (ArrayList<Square> line : this.tab) {
            for (Square s : line) {
                s.duplicateSelection();
            }
        }

        selectionBeingMoved = true;
    }

    public void toggleReaction() {
        this.mustReact = !this.mustReact;
        System.out.println("Reaction " + (mustReact ? "activated." : "deactivated."));
        for (ArrayList<Square> list : tab) {
            for (Square s : list) {
                s.setMustReact(this.mustReact);
            }
        }
    }

    public void toggleParticleType() {
        switch (this.nextSourcesType) {
        case "typeA":
            this.nextSourcesType = "typeB";
            break;
        case "typeB":
            this.nextSourcesType = "typeC";
            break;
        case "typeC":
            this.nextSourcesType = "typeA";
            break;
        }
        // Update the squares for manual particle creation
        for (ArrayList<Square> list : tab) {
            for (Square s : list) {
                if (!s.isSource()) {
                    s.setSourceType(nextSourcesType);
                }
            }
        }
    }

    public String getParticleType() {
        return this.nextSourcesType;
    }

    /**
     * Compute how much speeds are changed by gravity BETWEEN PARTICLES during
     * the period dt
     *
     * @param dt
     */
    private void applySelfGravity(double dt) {
//        computeSelfGravityWithSquares(dt);
        computeSelfGravityExactly(dt);
    }

    private void computeSelfGravityExactly(double dt) {
//        System.out.println("self gravity");

        // TODO: these lists need to exist and not be recomputed every time
        ArrayList<Square> allSquares = getAllSquares();

        ArrayList<Particle> allParticles = new ArrayList<>();
        for (Square s : allSquares) {
            allParticles.addAll(s.particleList);
        }

        for (int index0 = 0; index0 < allParticles.size(); index0++) {
            Particle particle0 = allParticles.get(index0);
            for (int index1 = index0 + 1; index1 < allParticles.size(); index1++) {
                Particle particle1 = allParticles.get(index1);
                particle0.pullWithGravity(particle1, dt);
            }
        }
    }

//    /**
//     * Gravity is computed exactly for particles in neighboring squares
//     * and
//     * approimately for particles in distant squares
//     *
//     * @param dt
//     */
//    private void computeSelfGravityWithSquares(double dt) {
//
//        // Compute the mass of all squares.
//        computeAllSquaresMasses();
//
//        ArrayList<Square> squareList = getAllSquares();
//        for (int i = 0; i < squareList.size(); i++) {
//            Square si = squareList.get(i);
//            if (si.mass != 0) {
//                // Special case for the actions inside the i-th square
//                si.applyGravity(dt);
//                // TODO FIXME maybe avoid computing that force twice...
//
//                // Generic action for all the next squares.
//                for (int j = i + 1; j < squareList.size(); j++) {
//                    Square sj = squareList.get(j);
//                    if (sj.mass != 0) {
//                        // Compute the gravity pull that square i feels from square j.
//                        si.applyGravity(dt, sj);
//                    }
//                }
//            }
//        }
//    }
    private void computeAllSquaresMasses() {
        for (ArrayList<Square> line : tab) {
            for (Square s : line) {
                s.computeMass();
            }
        }
    }

    /**
     * Increase or decrease the amount of resources available on the terrain for
     * the particles to feed.
     *
     * @param b true to increase the amount of resources, false to decrease it.
     */
    public void increaseResources(boolean b) {
        for (ArrayList<Square> list : tab) {
            for (Square s : list) {
                s.increaseResources(b);
            }
        }
    }

    private void computeRectangleParticleInteractions() {

        for (Square s : getAllSquares()) {
            for (Particle p : s.particleList) {

                for (Rectangle r : rectangleList) {
                    r.actOnParticle(p);
                }
            }
        }
    }

    public void createTorus(int nbParticules, double radius) {

        double coefSpeed = 0.01;

        // Delete all particles
        selectEverything();
        deleteSelection();

        for (int i = 0; i < nbParticules; i++) {
            double x = radius * Math.cos(2 * Math.PI * i / nbParticules);
            double y = radius * Math.sin(2 * Math.PI * i / nbParticules);
            double vx = -y * coefSpeed;
            double vy = x * coefSpeed;
            createOneParticle(x, y, vx, vy);
        }
    }

    private void computeCollisions() {

        // TODO: these lists need to exist and not be recomputed every time
        ArrayList<Square> allSquares = getAllSquares();

        ArrayList<Particle> allParticles = new ArrayList<>();
        for (Square s : allSquares) {
            allParticles.addAll(s.particleList);
        }
//        System.out.println("collisions: " + allParticles.size() + " particles");
        for (int index0 = 0; index0 < allParticles.size(); index0++) {
//            System.out.println("    index0 = " + index0);
            Particle particle0 = allParticles.get(index0);
            for (int index1 = index0 + 1; index1 < allParticles.size(); index1++) {
//                System.out.println("        index1 = " + index1);
                Particle particle1 = allParticles.get(index1);
                particle0.computeCollision(particle1);
            }
        }
    }
}
