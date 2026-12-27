import React, { useEffect, useRef, useState } from "react";
import { renderVhsFrontToCanvas, renderVhsSpineToCanvas } from "../engine/vhsArtEngine";

export default function VhsBox3D({ film, showStickers = true }) {
  const spineCanvasRef = useRef(null);
  const frontCanvasRef = useRef(null);
  const [rotY, setRotY] = useState(24);
  const [rotX, setRotX] = useState(-4);
  const dragRef = useRef(null);

  useEffect(() => {
    if (spineCanvasRef.current && film) {
      renderVhsSpineToCanvas(spineCanvasRef.current, film, { showStickers });
    }
    if (frontCanvasRef.current && film) {
      renderVhsFrontToCanvas(frontCanvasRef.current, film);
    }
  }, [
    film?.id,
    film?.title,
    film?.year,
    film?.director,
    film?.rating,
    film?.pending,
    film?.posterPath,
    film?.logoPath,
    film?.arch,
    film?.font,
    film?.scheme,
    film?.seed,
    film?.v,
    showStickers,
  ]);

  const onPointerDown = (e) => {
    dragRef.current = { x: e.clientX, y: e.clientY, startY: rotY, startX: rotX };
    e.currentTarget.setPointerCapture(e.pointerId);
  };
  const onPointerMove = (e) => {
    if (!dragRef.current) return;
    const dx = e.clientX - dragRef.current.x;
    const dy = e.clientY - dragRef.current.y;
    setRotY(Math.max(-35, Math.min(72, dragRef.current.startY + dx * 0.45)));
    setRotX(Math.max(-18, Math.min(18, dragRef.current.startX - dy * 0.25)));
  };
  const onPointerUp = () => {
    dragRef.current = null;
  };

  return (
    <div
      className="vhs-3d-stage"
      onPointerDown={onPointerDown}
      onPointerMove={onPointerMove}
      onPointerUp={onPointerUp}
      onPointerCancel={onPointerUp}
      title="Arrastra para girar la caja VHS"
    >
      <div
        className="vhs-3d-box"
        style={{ transform: `rotateX(${rotX}deg) rotateY(${rotY}deg)` }}
      >
        <div className="vhs-3d-front">
          <canvas ref={frontCanvasRef} style={{ width: "100%", height: "100%", display: "block" }} />
        </div>
        <div className="vhs-3d-spine">
          <canvas ref={spineCanvasRef} />
        </div>
      </div>
    </div>
  );
}
