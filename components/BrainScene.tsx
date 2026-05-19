import { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls';

const BrainScene = () => {
  const mountRef = useRef(null);
  const [neurons, setNeurons] = useState([]);
  const [spikesPerSecond, setSpikesPerSecond] = useState(0);
  const [networkActivity, setNetworkActivity] = useState(0);
  const [isPaused, setIsPaused] = useState(false);

  useEffect(() => {
    const scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(75, window.innerWidth / window.innerHeight, 0.1, 1000);
    const renderer = new THREE.WebGLRenderer();
    renderer.setSize(window.innerWidth, window.innerHeight);
    mountRef.current.appendChild(renderer.domElement);

    const controls = new OrbitControls(camera, renderer.domElement);
    camera.position.z = 50;

    const hemisphereLight = new THREE.HemisphereLight(0xffffff, 0x000000, 0.6);
    scene.add(hemisphereLight);

    const pointLight = new THREE.PointLight(0xffffff, 1);
    pointLight.position.set(50, 50, 50);
    scene.add(pointLight);

    const neuronGeometry = new THREE.SphereGeometry(0.5, 16, 16);
    const neuronMaterial = new THREE.MeshBasicMaterial({ color: 0x00ff00 });
    const neuronMesh = new THREE.InstancedMesh(neuronGeometry, neuronMaterial, 1000);
    scene.add(neuronMesh);

    const clock = new THREE.Clock();

    const animate = () => {
      if (!isPaused) {
        const elapsedTime = clock.getElapsedTime();
        neuronMesh.scale.setScalar(1 + 0.05 * Math.sin(elapsedTime));
        renderer.render(scene, camera);
      }
      requestAnimationFrame(animate);
    };

    animate();

    const fetchNeurons = async () => {
      try {
        const response = await fetch('http://localhost:8080/brain/state');
        const data = await response.json();
        setNeurons(data);
        // Update spikes and activity rate based on data
        const spikes = data.filter((neuron) => neuron.fired).length;
        setSpikesPerSecond(spikes);
        setNetworkActivity((spikes / data.length) * 100);
      } catch (error) {
        console.error('Error fetching neuron data:', error);
      }
    };

    const interval = setInterval(fetchNeurons, 200);

    return () => {
      clearInterval(interval);
      mountRef.current.removeChild(renderer.domElement);
    };
  }, [isPaused]);

  return (
    <div>
      <div ref={mountRef}></div>
      <div className="hud">
        <p>Neurons: {neurons.length}</p>
        <p>Spikes per second: {spikesPerSecond}</p>
        <p>Network activity: {networkActivity.toFixed(2)}%</p>
        <button onClick={() => setIsPaused(!isPaused)}>
          {isPaused ? 'Resume' : 'Pause'} Simulation
        </button>
      </div>
    </div>
  );
};

export default BrainScene;
